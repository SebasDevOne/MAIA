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
}
