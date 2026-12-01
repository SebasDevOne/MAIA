package com.maia.agent.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.maia.agent.application.port.out.AssignmentPort;
import com.maia.agent.application.port.out.DecisionLogPort;
import com.maia.agent.application.port.out.DecisionLogPort.AgentDecisionRecord;
import com.maia.agent.application.port.out.StatusHistoryPort;
import com.maia.agent.application.port.out.StatusTransitionPort;
import com.maia.agent.application.port.out.TechnicianPort;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.DecisionType;
import com.maia.agent.domain.model.ReviewStatus;
import com.maia.agent.domain.model.TechnicianCandidate;
import com.maia.agent.domain.model.TicketStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AutoAssignmentServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-22T12:00:00Z");

    private final TechnicianPort technicians = mock(TechnicianPort.class);
    private final AssignmentPort assignments = mock(AssignmentPort.class);
    private final DecisionLogPort decisionLog = mock(DecisionLogPort.class);
    private final StatusTransitionPort transitions = mock(StatusTransitionPort.class);
    private final StatusHistoryPort history = mock(StatusHistoryPort.class);

    private AutoAssignmentService service;

    @BeforeEach
    void setUp() {
        service = new AutoAssignmentService(new TechnicianAllocator(technicians), assignments, decisionLog,
                new AgentStatusChanger(transitions, history), Clock.fixed(NOW, ZoneOffset.UTC));
        given(transitions.isAllowedForAgent(TicketStatus.IN_TRIAGE, TicketStatus.ASSIGNED)).willReturn(true);
        given(decisionLog.record(any())).willReturn(50L);
    }

    @Test
    void assignsLeastLoadedTechnicianAndSignsEverythingWithTheDecision() {
        TechnicianCandidate busy = new TechnicianCandidate(1L, 2, 5, 3, 5);
        TechnicianCandidate free = new TechnicianCandidate(2L, 3, 2, 1, 5);
        given(technicians.findEligible(7L, 2)).willReturn(List.of(busy, free));
        given(technicians.lockAndReload(2L, 7L, 2)).willReturn(Optional.of(free));
        AgentTicket ticket = triagedTicket();

        service.assignAfterTriage(ticket);

        AgentDecisionRecord decision = capturedDecision();
        assertThat(decision.type()).isEqualTo(DecisionType.ASSIGNMENT);
        assertThat(decision.reviewStatus()).isEqualTo(ReviewStatus.NOT_REQUIRED);
        assertThat(decision.confidence()).isEqualByComparingTo("1");
        assertThat(decision.payload()).containsEntry("technicianId", 2L).containsEntry("technicianLoad", 1);
        verify(assignments).create(10L, 2L, 50L, NOW);
        verify(history).record(10L, TicketStatus.IN_TRIAGE, TicketStatus.ASSIGNED, 50L, "Asignacion automatica");
        assertThat(ticket.status()).isEqualTo(TicketStatus.ASSIGNED);
        assertThat(ticket.requiresReview()).isFalse();
    }

    @Test
    void withoutEligibleTechnicianTicketStaysUnassignedAndGoesToReview() {
        given(technicians.findEligible(7L, 2)).willReturn(List.of(new TechnicianCandidate(1L, 2, 5, 5, 5)));
        AgentTicket ticket = triagedTicket();

        service.assignAfterTriage(ticket);

        AgentDecisionRecord decision = capturedDecision();
        assertThat(decision.reviewStatus()).isEqualTo(ReviewStatus.PENDING);
        assertThat(decision.justification()).contains("Sin tecnico elegible");
        assertThat(ticket.requiresReview()).isTrue();
        assertThat(ticket.status()).isEqualTo(TicketStatus.IN_TRIAGE);
        verify(assignments, never()).create(any(), anyLong(), any(), any());
        verify(history, never()).record(any(), any(), eq(TicketStatus.ASSIGNED), any(), any());
    }

    private AgentDecisionRecord capturedDecision() {
        ArgumentCaptor<AgentDecisionRecord> captor = ArgumentCaptor.forClass(AgentDecisionRecord.class);
        verify(decisionLog).record(captor.capture());
        return captor.getValue();
    }

    private static AgentTicket triagedTicket() {
        return new AgentTicket(10L, "VPN", "No conecta", true, NOW, TicketStatus.IN_TRIAGE, 7L, 4, 3, null, 3L,
                2, 0, false);
    }
}
