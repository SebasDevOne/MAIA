package com.maia.agent.application.port.out;

import java.math.BigDecimal;
import java.util.List;

/** Busqueda full-text en la base de conocimiento (solution_article). */
public interface SolutionSearchPort {

    record ArticleMatch(Long articleId, String title, String snippet, BigDecimal score) {}

    List<ArticleMatch> searchByText(String queryText, Long categoryId, int limit);
}
