package com.maia.agent.infrastructure.adapter.out.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface SolutionSuggestionJpaRepository extends JpaRepository<SolutionSuggestionEntity, Long> {

    boolean existsByTicketIdAndArticleId(Long ticketId, Long articleId);

    @Query("""
            SELECT new com.maia.agent.infrastructure.adapter.out.persistence.SuggestionRow(
                       s.id, s.ticketId, s.articleId, a.title, left(a.content, 200),
                       s.similarityScore, s.accepted, s.createdAt)
              FROM SolutionSuggestionEntity s
              JOIN SolutionArticleEntity a ON a.id = s.articleId
             WHERE s.ticketId = :ticketId
             ORDER BY s.createdAt
            """)
    List<SuggestionRow> findViewsByTicketId(@Param("ticketId") Long ticketId);
}
