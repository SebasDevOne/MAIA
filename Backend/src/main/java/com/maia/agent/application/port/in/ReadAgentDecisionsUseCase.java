package com.maia.agent.application.port.in;

import com.maia.agent.domain.model.DecisionType;
import com.maia.agent.domain.model.ReviewStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Consulta de las decisiones del agente por ticket (HU-17). */
public interface ReadAgentDecisionsUseCase {

    List<AgentDecisionView> findByTicket(Long ticketId);

    record AgentDecisionView(Long id, Long ticketId, DecisionType type, String justification,
                             BigDecimal confidence, ReviewStatus reviewStatus,
                             Map<String, Object> payload, Instant createdAt) {
    }
}
