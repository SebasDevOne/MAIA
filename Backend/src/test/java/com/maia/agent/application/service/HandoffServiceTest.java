package com.maia.agent.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.maia.agent.application.port.out.DecisionLogPort;
import com.maia.agent.application.port.out.DecisionLogPort.AgentDecisionRecord;
import com.maia.agent.application.port.out.TicketSlaPort;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.DecisionType;
import com.maia.agent.domain.model.ReviewStatus;
import com.maia.agent.domain.model.TicketStatus;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class HandoffServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-22T15:00:00Z");

    private final DecisionLogPort decisionLog = mock(DecisionLogPort.class);
    private final TicketSlaPort ticketSla = mock(TicketSlaPort.class);
    private final HandoffService service = new HandoffService(decisionLog, ticketSla);

    @Test
    void handoffFlagsReviewRecordsPendingDecisionAndKeepsRiskMark() {
        given(decisionLog.record(any())).willReturn(7L);
        AgentTicket ticket = new AgentTicket(1L, "t", "d", true, NOW, TicketStatus.ASSIGNED, 3L, 3, 3, null, 2L,
                1, 2, false);

        Long decisionId = service.handOff(ticket, "limite de reasignaciones alcanzado (2/2)",
                Map.of("maxAutoReassignments", 2), NOW);

        assertThat(decisionId).isEqualTo(7L);
        assertThat(ticket.requiresReview()).isTrue();
        ArgumentCaptor<AgentDecisionRecord> captor = ArgumentCaptor.forClass(AgentDecisionRecord.class);
        verify(decisionLog).record(captor.capture());
        AgentDecisionRecord decision = captor.getValue();
        assertThat(decision.type()).isEqualTo(DecisionType.HANDOFF);
        assertThat(decision.reviewStatus()).isEqualTo(ReviewStatus.PENDING);
        assertThat(decision.confidence()).isEqualByComparingTo("1");
        assertThat(decision.justification()).contains("limite de reasignaciones alcanzado (2/2)");
        assertThat(decision.payload()).containsEntry("autoReassignmentCount", 2).containsEntry("maxAutoReassignments", 2);
        verify(ticketSla).markEvaluated(1L, NOW, false);
    }
}
