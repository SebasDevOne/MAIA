package com.maia.agent.infrastructure.adapter.out.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface SolutionSuggestionJpaRepository extends JpaRepository<SolutionSuggestionEntity, Long> {

    boolean existsByTicketIdAndArticleId(Long ticketId, Long articleId);

    boolean existsByTicketIdAndSimilarTicketId(Long ticketId, Long similarTicketId);

    @Query("""
            SELECT new com.maia.agent.infrastructure.adapter.out.persistence.SuggestionRow(
                       s.id, s.ticketId, s.articleId, s.similarTicketId,
                       coalesce(a.title, t.title), coalesce(left(a.content, 200), left(t.solution, 200)),
                       s.similarityScore, s.accepted, s.createdAt)
              FROM SolutionSuggestionEntity s
              LEFT JOIN SolutionArticleEntity a ON a.id = s.articleId
              LEFT JOIN TicketEntity t ON t.id = s.similarTicketId
             WHERE s.ticketId = :ticketId
             ORDER BY s.createdAt, s.id
            """)
    List<SuggestionRow> findViewsByTicketId(@Param("ticketId") Long ticketId);
}
