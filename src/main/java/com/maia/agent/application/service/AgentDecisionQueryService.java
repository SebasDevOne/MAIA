package com.maia.agent.application.service;

import com.maia.agent.application.port.in.ReadAgentDecisionsUseCase;
import com.maia.agent.application.port.out.DecisionQueryPort;
import java.util.List;

/** HU-17: consulta de decisiones del agente por ticket. */
public class AgentDecisionQueryService implements ReadAgentDecisionsUseCase {

    private final DecisionQueryPort queryPort;

    public AgentDecisionQueryService(DecisionQueryPort queryPort) {
        this.queryPort = queryPort;
    }

    @Override
    public List<AgentDecisionView> findByTicket(Long ticketId) {
        return queryPort.findByTicketOrderByCreatedAt(ticketId);
    }
}
