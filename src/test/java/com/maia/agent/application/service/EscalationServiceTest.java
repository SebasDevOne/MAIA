package com.maia.agent.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.maia.agent.application.port.in.ReadAgentSettingsUseCase;
import com.maia.agent.application.port.in.ScanAtRiskTicketsUseCase.ScanReport;
import com.maia.agent.application.port.out.AssignmentPort;
import com.maia.agent.application.port.out.AssignmentPort.CurrentAssignment;
import com.maia.agent.application.port.out.AtRiskTicketPort;
import com.maia.agent.application.port.out.AtRiskTicketPort.RiskSnapshot;
import com.maia.agent.application.port.out.DecisionLogPort;
import com.maia.agent.application.port.out.SlaPolicyPort;
import com.maia.agent.application.port.out.StatusHistoryPort;
import com.maia.agent.application.port.out.StatusTransitionPort;
import com.maia.agent.application.port.out.TechnicianPort;
import com.maia.agent.application.port.out.TicketPort;
import com.maia.agent.application.port.out.TicketSlaPort;
import com.maia.agent.application.port.out.UnitOfWorkPort.ConcurrentUpdateException;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.SlaPolicy;
import com.maia.agent.domain.model.TicketStatus;
import com.maia.agent.support.DirectUnitOfWork;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EscalationServiceTest {

    private static final Instant CREATED = Instant.parse("2026-11-22T08:00:00Z");
    private static final Instant NOW = CREATED.plus(Duration.ofMinutes(60));

    private final AtRiskTicketPort atRisk = mock(AtRiskTicketPort.class);
    private final TicketPort tickets = mock(TicketPort.class);
    private final SlaPolicyPort slaPolicies = mock(SlaPolicyPort.class);
    private final TicketSlaPort ticketSla = mock(TicketSlaPort.class);
    private final AssignmentPort assignments = mock(AssignmentPort.class);
    private final TechnicianPort technicians = mock(TechnicianPort.class);
    private final DecisionLogPort decisionLog = mock(DecisionLogPort.class);
    private final StatusTransitionPort transitions = mock(StatusTransitionPort.class);
    private final StatusHistoryPort history = mock(StatusHistoryPort.class);
    private final ReadAgentSettingsUseCase settings = mock(ReadAgentSettingsUseCase.class);

    private EscalationService service;

    @BeforeEach
    void setUp() {
        service = new EscalationService(atRisk, tickets, slaPolicies, ticketSla, assignments,
                new TechnicianAllocator(technicians), decisionLog, new AgentStatusChanger(transitions, history),
                new HandoffService(decisionLog, ticketSla), settings, new DirectUnitOfWork(),
                Clock.fixed(NOW, ZoneOffset.UTC), 50);
        given(settings.escalationCooldown()).willReturn(Duration.ofMinutes(10));
        given(slaPolicies.findByPriorityId(3L)).willReturn(Optional.of(new SlaPolicy(3L, 60, 480, 90, 2)));
        given(decisionLog.record(any())).willReturn(1L);
    }

    @Test
    void failureInOneTicketDoesNotStopTheOthers() {
        given(atRisk.findCandidateIds(50)).willReturn(List.of(1L, 2L));
        given(tickets.findById(1L)).willThrow(new IllegalStateException("fallo inesperado"));
        givenAtRiskTicket(2L, 2);   // limite alcanzado -> HANDOFF

        ScanReport report = service.scan();

        assertThat(report.failed()).isEqualTo(1);
        assertThat(report.handedOff()).isEqualTo(1);
    }

    @Test
    void repeatedVersionConflictSkipsTicketUntilNextCycle() {
        given(atRisk.findCandidateIds(50)).willReturn(List.of(1L));
        given(tickets.findById(1L)).willThrow(new ConcurrentUpdateException("version", null));

        ScanReport report = service.scan();

        assertThat(report.skipped()).isEqualTo(1);
        assertThat(report.failed()).isZero();
    }

    @Test
    void cooldownWritesNothing() {
        given(atRisk.findCandidateIds(50)).willReturn(List.of(1L));
        givenAtRiskTicket(1L, 0);
        given(assignments.findCurrent(1L)).willReturn(Optional.of(new CurrentAssignment(9L, 4L,
                NOW.minus(Duration.ofMinutes(3)))));

        assertThat(service.scan().skipped()).isEqualTo(1);
        verifyNoInteractions(decisionLog, ticketSla, technicians);
        verify(tickets, never()).save(any());
    }

    @Test
    void limitIsCheckedBeforeLookingForTechnicians() {
        given(atRisk.findCandidateIds(50)).willReturn(List.of(1L));
        givenAtRiskTicket(1L, 2);

        assertThat(service.scan().handedOff()).isEqualTo(1);
        verify(technicians, never()).findEligible(any(), anyInt());
        verify(ticketSla).markEvaluated(1L, NOW, false);
    }

    private void givenAtRiskTicket(long id, int reassignments) {
        given(tickets.findById(id)).willReturn(Optional.of(new AgentTicket(id, "t", "d", true, CREATED,
                TicketStatus.ASSIGNED, 7L, 4, 3, null, 3L, 1, reassignments, false)));
        given(atRisk.findRisk(id)).willReturn(Optional.of(new RiskSnapshot(id, CREATED.plus(Duration.ofMinutes(480)),
                true)));
    }
}
