package com.maia.agent.infrastructure.adapter.out.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface SolutionSuggestionJpaRepository extends JpaRepository<SolutionSuggestionEntity, Long> {

    List<SolutionSuggestionEntity> findByTicketIdOrderByCreatedAtAsc(Long ticketId);

    boolean existsByTicketIdAndArticleId(Long ticketId, Long articleId);
}
