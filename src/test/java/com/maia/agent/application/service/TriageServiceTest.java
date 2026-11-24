package com.maia.agent.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.maia.agent.application.port.in.ReadAgentSettingsUseCase;
import com.maia.agent.application.port.out.AgentMetricsPort;
import com.maia.agent.application.port.out.AgentMetricsPort.TriageOutcome;
import com.maia.agent.application.port.out.ClassificationCatalogPort;
import com.maia.agent.application.port.out.CustomerFactorPort;
import com.maia.agent.application.port.out.DecisionLogPort;
import com.maia.agent.application.port.out.DecisionLogPort.AgentDecisionRecord;
import com.maia.agent.application.port.out.LlmClientPort;
import com.maia.agent.application.port.out.LlmClientPort.LlmInvalidResponseException;
import com.maia.agent.application.port.out.LlmClientPort.LlmUnavailableException;
import com.maia.agent.application.port.out.LlmClientPort.TriageResult;
import com.maia.agent.application.port.out.RevisionPolicyPort;
import com.maia.agent.application.port.out.StatusHistoryPort;
import com.maia.agent.application.port.out.StatusTransitionPort;
import com.maia.agent.application.port.out.TicketPort;
import com.maia.agent.application.port.out.TriageRetryPort;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.Category;
import com.maia.agent.domain.model.CustomerFactor;
import com.maia.agent.domain.model.DecisionType;
import com.maia.agent.domain.model.PriorityRange;
import com.maia.agent.domain.model.ReviewStatus;
import com.maia.agent.domain.model.TicketStatus;
import com.maia.agent.support.DirectUnitOfWork;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TriageServiceTest {

    private static final long TICKET_ID = 10L;
    private static final Category NETWORK = new Category(7L, "Redes", 2);
    private static final Instant NOW = Instant.parse("2026-11-22T10:30:00Z");

    private final TicketPort tickets = mock(TicketPort.class);
    private final ClassificationCatalogPort catalog = mock(ClassificationCatalogPort.class);
    private final CustomerFactorPort customerFactors = mock(CustomerFactorPort.class);
    private final LlmClientPort llm = mock(LlmClientPort.class);
    private final RevisionPolicyPort revisionPolicy = mock(RevisionPolicyPort.class);
    private final DecisionLogPort decisionLog = mock(DecisionLogPort.class);
    private final StatusTransitionPort transitions = mock(StatusTransitionPort.class);
    private final StatusHistoryPort history = mock(StatusHistoryPort.class);
    private final SlaPlanner slaPlanner = mock(SlaPlanner.class);
    private final PostTriageAssignment assignment = mock(PostTriageAssignment.class);
    private final ReadAgentSettingsUseCase settings = mock(ReadAgentSettingsUseCase.class);
    private final InMemoryRetries retries = new InMemoryRetries();
    private final AgentMetricsPort metrics = mock(AgentMetricsPort.class);

    private TriageService service;
    private AgentTicket savedTicket;

    @BeforeEach
    void setUp() {
        service = new TriageService(tickets, catalog, customerFactors, llm, revisionPolicy, decisionLog,
                new AgentStatusChanger(transitions, history), slaPlanner, assignment, new DirectUnitOfWork(),
                retries, settings, Clock.fixed(NOW, ZoneOffset.UTC), metrics);
        given(settings.triageMaxAttempts()).willReturn(3);
        given(settings.triageRecoveryAge()).willReturn(Duration.ofMinutes(5));
        given(tickets.findById(TICKET_ID)).willAnswer(inv -> Optional.of(ticketIn(TicketStatus.NEW)));
        given(catalog.findActiveCategories()).willReturn(List.of(NETWORK, new Category(8L, "Hardware", 1)));
        given(catalog.findPriorityRanges()).willReturn(List.of(
                new PriorityRange(1L, "LOW", 1, new BigDecimal("0"), new BigDecimal("6")),
                new PriorityRange(2L, "MEDIUM", 2, new BigDecimal("6"), new BigDecimal("12")),
                new PriorityRange(3L, "HIGH", 3, new BigDecimal("12"), new BigDecimal("20")),
                new PriorityRange(4L, "CRITICAL", 4, new BigDecimal("20"), new BigDecimal("38"))));
        given(customerFactors.findForTicket(TICKET_ID)).willReturn(CustomerFactor.of("PREMIUM", new BigDecimal("1.25")));
        given(transitions.isAllowedForAgent(any(), any())).willReturn(true);
        given(decisionLog.record(any())).willReturn(99L);
        given(slaPlanner.planProvisional(any())).willReturn(Optional.of("MEDIUM"));
        org.mockito.Mockito.doAnswer(inv -> savedTicket = inv.getArgument(0)).when(tickets).save(any());
    }

    @Test
    void confidentClassificationUpdatesTicketRecordsDecisionAndContinuesToAssignment() {
        given(llm.classify(any())).willReturn(new TriageResult(7L, 4, 3, new BigDecimal("0.95"), "Falla de red"));
        given(revisionPolicy.needsReview(new BigDecimal("0.95"))).willReturn(false);

        service.triage(TICKET_ID);

        AgentDecisionRecord decision = capturedDecision();
        assertThat(decision.type()).isEqualTo(DecisionType.TRIAGE);
        assertThat(decision.reviewStatus()).isEqualTo(ReviewStatus.NOT_REQUIRED);
        assertThat(decision.justification()).contains("Factor de tipo de cliente aplicado: 1.25 (PREMIUM)")
                .contains("= 15.00").contains("HIGH");
        assertThat(decision.payload()).containsEntry("factor", new BigDecimal("1.25"))
                .containsEntry("score", new BigDecimal("15.00")).containsEntry("urgency", 4);

        assertThat(savedTicket.status()).isEqualTo(TicketStatus.IN_TRIAGE);
        assertThat(savedTicket.categoryId()).isEqualTo(7L);
        assertThat(savedTicket.priorityScore()).isEqualByComparingTo("15.00");
        assertThat(savedTicket.priorityId()).isEqualTo(3L);
        assertThat(savedTicket.requiredSupportLevel()).isEqualTo(2);
        assertThat(savedTicket.requiresReview()).isFalse();

        verify(history).record(TICKET_ID, TicketStatus.NEW, TicketStatus.IN_TRIAGE, 99L, "Clasificacion del agente");
        verify(slaPlanner).plan(any());
        verify(assignment).assignAfterTriage(any());
        verify(metrics).triageFinished(TriageOutcome.UNASSIGNED);   // el doble de asignacion devuelve false
    }

    @Test
    void assignedTicketIsReportedAsAssigned() {
        given(llm.classify(any())).willReturn(new TriageResult(7L, 4, 3, new BigDecimal("0.95"), "Falla de red"));
        given(assignment.assignAfterTriage(any())).willReturn(true);

        service.triage(TICKET_ID);

        verify(metrics).triageFinished(TriageOutcome.ASSIGNED);
    }

    @Test
    void lowConfidenceGoesToReviewAndIsNotAssigned() {
        given(llm.classify(any())).willReturn(new TriageResult(7L, 2, 2, new BigDecimal("0.40"), "Dudoso"));
        given(revisionPolicy.needsReview(new BigDecimal("0.40"))).willReturn(true);

        service.triage(TICKET_ID);

        assertThat(capturedDecision().reviewStatus()).isEqualTo(ReviewStatus.PENDING);
        assertThat(savedTicket.requiresReview()).isTrue();
        assertThat(savedTicket.status()).isEqualTo(TicketStatus.IN_TRIAGE);
        verify(slaPlanner).plan(any());
        verify(assignment, never()).assignAfterTriage(any());
        verify(metrics).triageFinished(TriageOutcome.LOW_CONFIDENCE);
    }

    @Test
    void unavailableLlmKeepsTicketInNewAndSchedulesRetryWithBackoff() {
        given(llm.classify(any())).willThrow(new LlmUnavailableException("timeout"));

        service.triage(TICKET_ID);
        assertThat(retries.attempts.get(TICKET_ID)).isEqualTo(1);
        assertThat(retries.next.get(TICKET_ID)).isEqualTo(NOW.plus(Duration.ofMinutes(5)));

        service.triage(TICKET_ID);
        assertThat(retries.attempts.get(TICKET_ID)).isEqualTo(2);
        assertThat(retries.next.get(TICKET_ID)).isEqualTo(NOW.plus(Duration.ofMinutes(10)));

        // Sin decision, sin cambio de estado y sin guardar el ticket: sigue en NEW
        verifyNoInteractions(decisionLog, history, slaPlanner, assignment);
        verify(metrics, org.mockito.Mockito.times(2)).triageFinished(TriageOutcome.RETRY_SCHEDULED);
        verify(tickets, never()).save(any());
    }

    @Test
    void exhaustedRetriesSendTicketToReviewWithZeroConfidence() {
        given(llm.classify(any())).willThrow(new LlmUnavailableException("timeout"));
        retries.attempts.put(TICKET_ID, 2);   // el tercero es el ultimo (maximo 3)

        service.triage(TICKET_ID);

        AgentDecisionRecord decision = capturedDecision();
        assertThat(decision.confidence()).isEqualByComparingTo("0");
        assertThat(decision.reviewStatus()).isEqualTo(ReviewStatus.PENDING);
        assertThat(decision.justification()).contains("3 intento(s)").contains("timeout").contains("1.25 (PREMIUM)")
                .contains("SLA provisional de MEDIUM");
        assertThat(decision.payload()).containsEntry("provisionalSlaPriority", "MEDIUM");
        assertThat(retries.attempts.get(TICKET_ID)).isEqualTo(3);
        assertThat(savedTicket.status()).isEqualTo(TicketStatus.IN_TRIAGE);
        assertThat(savedTicket.requiresReview()).isTrue();
        assertThat(savedTicket.categoryId()).isNull();
        verify(history).record(eq(TICKET_ID), eq(TicketStatus.NEW), eq(TicketStatus.IN_TRIAGE), eq(99L), any());
        verify(slaPlanner).planProvisional(any());
        verify(slaPlanner, never()).plan(any());
        verifyNoInteractions(assignment);
        verify(metrics).triageFinished(TriageOutcome.RETRIES_EXHAUSTED);
    }

    @Test
    void invalidResponseGoesToReviewImmediatelyWithoutRetry() {
        given(llm.classify(any())).willThrow(new LlmInvalidResponseException("El servicio de IA respondio 400"));

        service.triage(TICKET_ID);

        assertThat(capturedDecision().justification()).contains("respuesta invalida").contains("400");
        assertThat(capturedDecision().confidence()).isEqualByComparingTo("0");
        assertThat(savedTicket.requiresReview()).isTrue();
        assertThat(retries.attempts).isEmpty();
        verify(slaPlanner).planProvisional(any());
        verify(metrics).triageFinished(TriageOutcome.INVALID_RESPONSE);
        verifyNoInteractions(assignment);
    }

    @Test
    void unknownCategoryFromLlmIsTreatedAsFailure() {
        given(llm.classify(any())).willReturn(new TriageResult(555L, 3, 3, new BigDecimal("0.99"), "x"));

        service.triage(TICKET_ID);

        assertThat(capturedDecision().confidence()).isEqualByComparingTo("0");
        assertThat(capturedDecision().justification()).contains("555");
        assertThat(savedTicket.requiresReview()).isTrue();
        verifyNoInteractions(assignment);
    }

    @Test
    void urgencyOutOfScaleIsTreatedAsFailure() {
        given(llm.classify(any())).willReturn(new TriageResult(7L, 9, 3, new BigDecimal("0.99"), "x"));

        service.triage(TICKET_ID);

        assertThat(capturedDecision().reviewStatus()).isEqualTo(ReviewStatus.PENDING);
        assertThat(capturedDecision().confidence()).isEqualByComparingTo("0");
    }

    @Test
    void ticketNotInNewIsIgnoredWithoutCallingTheLlm() {
        given(tickets.findById(TICKET_ID)).willReturn(Optional.of(ticketIn(TicketStatus.ASSIGNED)));

        service.triage(TICKET_ID);

        verifyNoInteractions(llm, decisionLog, history, slaPlanner, assignment, metrics);
        verify(tickets, never()).save(any());
    }

    @Test
    void ticketTriagedByAnotherWorkerWhileLlmWasThinkingIsNotTouched() {
        given(tickets.findById(TICKET_ID)).willReturn(
                Optional.of(ticketIn(TicketStatus.NEW)), Optional.of(ticketIn(TicketStatus.IN_TRIAGE)));
        given(llm.classify(any())).willReturn(new TriageResult(7L, 4, 3, new BigDecimal("0.95"), "x"));

        service.triage(TICKET_ID);

        verifyNoInteractions(decisionLog, history, slaPlanner, assignment, metrics);
    }

    private AgentDecisionRecord capturedDecision() {
        ArgumentCaptor<AgentDecisionRecord> captor = ArgumentCaptor.forClass(AgentDecisionRecord.class);
        verify(decisionLog).record(captor.capture());
        return captor.getValue();
    }

    private static AgentTicket ticketIn(TicketStatus status) {
        return new AgentTicket(TICKET_ID, "VPN caida", "No conecta", true, Instant.parse("2026-11-22T10:00:00Z"),
                status, null, null, null, null, null, 1, 0, false);
    }

    /** Doble en memoria del puerto de reintentos. */
    private static final class InMemoryRetries implements TriageRetryPort {

        final Map<Long, Integer> attempts = new HashMap<>();
        final Map<Long, Instant> next = new HashMap<>();

        @Override
        public int failedAttempts(Long ticketId) {
            return attempts.getOrDefault(ticketId, 0);
        }

        @Override
        public void recordFailedAttempt(Long ticketId, int failedAttempts, Instant nextAttemptAt, String lastError,
                                        Instant recordedAt) {
            attempts.put(ticketId, failedAttempts);
            next.put(ticketId, nextAttemptAt);
        }
    }
}
