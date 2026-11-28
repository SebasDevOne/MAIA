package com.maia.agent.infrastructure.adapter.out.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.maia.agent.application.port.out.DecisionReviewPort;
import com.maia.agent.domain.model.ReviewStatus;
import java.time.Instant;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** HU-11: actualiza los campos de revision usando una query nativa (los campos del agente son updatable=false). */
@Component
class JpaDecisionReviewAdapter implements DecisionReviewPort {

    private final AgentDecisionJpaRepository repository;
    private final ObjectMapper objectMapper;

    JpaDecisionReviewAdapter(AgentDecisionJpaRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public boolean markReviewed(Long decisionId, ReviewStatus newStatus, Long reviewerId, Instant reviewedAt,
                                Map<String, Object> correction) {
        String correctionJson = null;
        if (correction != null) {
            try {
                correctionJson = objectMapper.writeValueAsString(correction);
            } catch (JsonProcessingException e) {
                throw new IllegalArgumentException("No se pudo serializar la correccion", e);
            }
        }
        int updated = repository.review(decisionId, newStatus.name(), reviewerId, reviewedAt, correctionJson);
        return updated > 0;
    }
}
