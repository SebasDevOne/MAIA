package com.maia.agent.application.service;

import com.maia.agent.application.port.out.DecisionLogPort;
import com.maia.agent.application.port.out.DecisionLogPort.AgentDecisionRecord;
import com.maia.agent.application.port.out.TicketSlaPort;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.DecisionType;
import com.maia.agent.domain.model.ReviewStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * HU-16: el agente se detiene y entrega el ticket a un humano. requires_review = true saca al ticket del
 * barrido de riesgo; la marca at_risk se conserva porque el riesgo sigue existiendo.
 */
public class HandoffService {

    private final DecisionLogPort decisionLog;
    private final TicketSlaPort ticketSla;

    public HandoffService(DecisionLogPort decisionLog, TicketSlaPort ticketSla) {
        this.decisionLog = decisionLog;
        this.ticketSla = ticketSla;
    }

    public Long handOff(AgentTicket ticket, String reason, Map<String, Object> context, Instant now) {
        ticket.flagForReview();
        Map<String, Object> payload = new LinkedHashMap<>(context);
        payload.put("reason", reason);
        payload.put("autoReassignmentCount", ticket.autoReassignmentCount());
        payload.put("requiredSupportLevel", ticket.requiredSupportLevel());
        Long decisionId = decisionLog.record(new AgentDecisionRecord(ticket.id(), DecisionType.HANDOFF,
                "El agente se detiene y entrega el ticket a revision humana: " + reason + ".",
                BigDecimal.ONE, ReviewStatus.PENDING, payload));
        ticketSla.markEvaluated(ticket.id(), now, false);
        return decisionId;
    }
}
