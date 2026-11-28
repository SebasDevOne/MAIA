package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.SolutionSearchPort;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Busqueda full-text sobre solution_article usando el indice GIN existente. */
@Component
class JpaSolutionSearchAdapter implements SolutionSearchPort {

    private static final String FTS_QUERY = """
            SELECT a.id,
                   a.title,
                   left(a.content, 200) AS snippet,
                   ts_rank(
                       to_tsvector('spanish', a.title || ' ' || a.content),
                       to_tsquery('spanish', :tsquery)
                   ) AS score
              FROM solution_article a
             WHERE a.active = true
               AND (:categoryId IS NULL OR a.category_id = :categoryId)
               AND to_tsvector('spanish', a.title || ' ' || a.content) @@ to_tsquery('spanish', :tsquery)
             ORDER BY score DESC
             LIMIT :lim
            """;

    private final EntityManager entityManager;

    JpaSolutionSearchAdapter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<ArticleMatch> searchByText(String queryText, Long categoryId, int limit) {
        String tsquery = toOrQuery(queryText);
        if (tsquery.isEmpty()) {
            return List.of();
        }
        Query query = entityManager.createNativeQuery(FTS_QUERY)
                .setParameter("tsquery", tsquery)
                .setParameter("categoryId", categoryId)
                .setParameter("lim", limit);
        List<Object[]> rows = query.getResultList();
        return rows.stream()
                .map(row -> new ArticleMatch(
                        ((Number) row[0]).longValue(),
                        (String) row[1],
                        (String) row[2],
                        row[3] instanceof BigDecimal bd ? bd : new BigDecimal(row[3].toString())))
                .toList();
    }

    /** Convierte texto libre en una tsquery OR: "red wifi campus" -> "red | wifi | campus". */
    private static String toOrQuery(String text) {
        return Arrays.stream(text.split("\\s+"))
                .map(w -> w.replaceAll("[^\\p{L}\\p{N}]", ""))
                .filter(w -> w.length() > 2)
                .collect(Collectors.joining(" | "));
    }
}
