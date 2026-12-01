package com.maia.agent.infrastructure.adapter.out.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface SolutionArticleJpaRepository extends JpaRepository<SolutionArticleEntity, Long> {

    /**
     * SQL nativo: la busqueda de texto completo (to_tsvector, ts_rank) es propia de PostgreSQL y usa el indice GIN.
     * El CAST permite que categoryId sea nulo (ticket aun sin clasificar).
     */
    @Query(value = """
            SELECT a.solution_article_id AS id,
                   a.solution_article_title AS title,
                   left(a.solution_article_content, 200) AS snippet,
                   CAST(ts_rank(to_tsvector('spanish', a.solution_article_title || ' ' || a.solution_article_content),
                                to_tsquery('spanish', :tsquery)) AS numeric) AS score
              FROM solution_article a
             WHERE a.solution_article_active
               AND (CAST(:categoryId AS bigint) IS NULL OR a.category_id = :categoryId)
               AND to_tsvector('spanish', a.solution_article_title || ' ' || a.solution_article_content) @@ to_tsquery('spanish', :tsquery)
             ORDER BY score DESC
             LIMIT :maxResults
            """, nativeQuery = true)
    List<ArticleMatchRow> search(@Param("tsquery") String tsquery, @Param("categoryId") Long categoryId,
                                 @Param("maxResults") int maxResults);

    /** HU-13: tickets de la misma categoria (si ya la hay) que se resolvieron y cuyo texto se parece. */
    @Query(value = """
            SELECT t.ticket_id AS id,
                   t.ticket_title AS title,
                   left(t.ticket_solution, 200) AS snippet,
                   CAST(ts_rank(to_tsvector('spanish', t.ticket_title || ' ' || t.ticket_description),
                                to_tsquery('spanish', :tsquery)) AS numeric) AS score
              FROM ticket t
              JOIN ticket_status s ON s.ticket_status_id = t.status_id
             WHERE t.ticket_active
               AND t.ticket_id <> :excludedId
               AND t.ticket_solution IS NOT NULL
               AND s.ticket_status_name IN ('RESOLVED', 'CLOSED')
               AND (CAST(:categoryId AS bigint) IS NULL OR t.category_id = :categoryId)
               AND to_tsvector('spanish', t.ticket_title || ' ' || t.ticket_description) @@ to_tsquery('spanish', :tsquery)
             ORDER BY score DESC
             LIMIT :maxResults
            """, nativeQuery = true)
    List<ArticleMatchRow> searchResolvedTickets(@Param("tsquery") String tsquery,
                                                @Param("categoryId") Long categoryId,
                                                @Param("excludedId") Long excludedId,
                                                @Param("maxResults") int maxResults);
}
