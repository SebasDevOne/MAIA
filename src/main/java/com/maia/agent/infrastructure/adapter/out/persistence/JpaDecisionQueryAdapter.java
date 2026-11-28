package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.in.ReadAgentDecisionsUseCase.AgentDecisionView;
import com.maia.agent.application.port.out.DecisionQueryPort;
import com.maia.agent.domain.model.ReviewStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** HU-17: lectura de decisiones del agente por ticket. */
@Component
class JpaDecisionQueryAdapter implements DecisionQueryPort {

    private final AgentDecisionJpaRepository repository;

    JpaDecisionQueryAdapter(AgentDecisionJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AgentDecisionView> findByTicketOrderByCreatedAt(Long ticketId) {
        return repository.findByTicketIdOrderByCreatedAtAsc(ticketId)
                .stream()
                .map(this::toView)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AgentDecisionView> findById(Long decisionId) {
        return repository.findById(decisionId).map(this::toView);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasPendingReview(Long ticketId) {
        return repository.existsByTicketIdAndReviewStatus(ticketId, ReviewStatus.PENDING);
    }

    private AgentDecisionView toView(AgentDecisionEntity e) {
        return new AgentDecisionView(
                e.getId(), e.getTicketId(), e.getType(), e.getJustification(),
                e.getConfidence(), e.getReviewStatus(), e.getPayload(), e.getCreatedAt());
    }
}
