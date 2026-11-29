package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.SolutionSearchPort;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Busqueda full-text sobre solution_article y ticket usando los indices GIN existentes. */
@Component
class JpaSolutionSearchAdapter implements SolutionSearchPort {

    private final SolutionArticleJpaRepository repository;

    JpaSolutionSearchAdapter(SolutionArticleJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ArticleMatch> searchByText(String queryText, Long categoryId, int limit) {
        String tsquery = toOrQuery(queryText);
        if (tsquery.isEmpty()) {
            return List.of();
        }
        return repository.search(tsquery, categoryId, limit).stream()
                .map(row -> new ArticleMatch(row.getId(), row.getTitle(), row.getSnippet(), row.getScore()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TicketMatch> searchResolvedTickets(String queryText, Long categoryId, Long excludedTicketId,
                                                   int limit) {
        String tsquery = toOrQuery(queryText);
        if (tsquery.isEmpty()) {
            return List.of();
        }
        return repository.searchResolvedTickets(tsquery, categoryId, excludedTicketId, limit).stream()
                .map(row -> new TicketMatch(row.getId(), row.getScore()))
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
