package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.DecisionReviewPort;
import com.maia.agent.domain.model.ReviewStatus;
import java.time.Instant;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** HU-11: actualiza los campos de revision de una decision. */
@Component
class JpaDecisionReviewAdapter implements DecisionReviewPort {

    private final AgentDecisionJpaRepository repository;

    JpaDecisionReviewAdapter(AgentDecisionJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public boolean markReviewed(Long decisionId, ReviewStatus newStatus, Long reviewerId, Instant reviewedAt,
                                Map<String, Object> correction) {
        return repository.review(decisionId, newStatus, reviewerId, reviewedAt, correction) > 0;
    }
}
