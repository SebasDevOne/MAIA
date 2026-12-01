package com.maia.agent.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.maia.agent.application.port.out.ClassificationCatalogPort;
import com.maia.agent.application.port.out.SlaPolicyPort;
import com.maia.agent.application.port.out.TicketSlaPort;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.PriorityRange;
import com.maia.agent.domain.model.SlaDeadlines;
import com.maia.agent.domain.model.SlaPolicy;
import com.maia.agent.domain.model.TicketStatus;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SlaPlannerTest {

    private static final Instant CREATED = Instant.parse("2026-11-22T08:00:00Z");

    private final SlaPolicyPort slaPolicies = mock(SlaPolicyPort.class);
    private final TicketSlaPort ticketSla = mock(TicketSlaPort.class);
    private final ClassificationCatalogPort catalog = mock(ClassificationCatalogPort.class);

    @BeforeEach
    void setUp() {
        given(catalog.findPriorityRanges()).willReturn(List.of(
                new PriorityRange(1L, "LOW", 1, BigDecimal.ZERO, new BigDecimal("6")),
                new PriorityRange(2L, "MEDIUM", 2, new BigDecimal("6"), new BigDecimal("12"))));
        given(slaPolicies.findByPriorityId(2L)).willReturn(Optional.of(new SlaPolicy(2L, 240, 1440, 90, 2)));
    }

    @Test
    void provisionalSlaUsesConfiguredPriorityWithoutChangingTheTicket() {
        SlaPlanner planner = new SlaPlanner(slaPolicies, ticketSla, catalog, "medium");
        AgentTicket ticket = unclassifiedTicket();

        assertThat(planner.planProvisional(ticket)).contains("MEDIUM");

        verify(ticketSla).saveDeadlines(10L, new SlaDeadlines(CREATED.plus(Duration.ofMinutes(240)),
                CREATED.plus(Duration.ofMinutes(1440))));
        assertThat(ticket.priorityId()).isNull();
    }

    @Test
    void unknownProvisionalPriorityLeavesTicketWithoutSlaInsteadOfFailing() {
        SlaPlanner planner = new SlaPlanner(slaPolicies, ticketSla, catalog, "URGENTISIMA");

        assertThat(planner.planProvisional(unclassifiedTicket())).isEmpty();
        verifyNoInteractions(ticketSla);
        verify(catalog).findPriorityRanges();
    }

    @Test
    void regularPlanUsesTheTicketPriority() {
        SlaPlanner planner = new SlaPlanner(slaPolicies, ticketSla, catalog, "MEDIUM");
        AgentTicket ticket = new AgentTicket(10L, "t", "d", true, CREATED, TicketStatus.IN_TRIAGE, 7L, 3, 3,
                new BigDecimal("9.00"), 2L, 1, 0, false);

        planner.plan(ticket);

        verify(ticketSla).saveDeadlines(any(), any());
    }

    private static AgentTicket unclassifiedTicket() {
        return new AgentTicket(10L, "t", "d", true, CREATED, TicketStatus.NEW, null, null, null, null, null, 1, 0,
                false);
    }
}
