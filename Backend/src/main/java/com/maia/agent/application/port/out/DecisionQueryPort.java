package com.maia.agent.application.port.out;

import com.maia.agent.application.port.in.ReadAgentDecisionsUseCase.AgentDecisionView;
import java.util.List;
import java.util.Optional;

/** Lectura de decisiones del agente (agent_decision) por ticket. */
public interface DecisionQueryPort {

    List<AgentDecisionView> findByTicketOrderByCreatedAt(Long ticketId);

    Optional<AgentDecisionView> findById(Long decisionId);
    /** Indica si al ticket le queda alguna decision esperando revision humana. */
    boolean hasPendingReview(Long ticketId);
}
