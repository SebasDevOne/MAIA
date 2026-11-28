package com.maia.agent.application.port.in;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * HU-13: sugerencia de soluciones historicas basadas en articulos de la base de conocimiento.
 */
public interface SolutionSuggestionUseCase {

    List<SuggestionView> generateForTicket(Long ticketId);

    List<SuggestionView> findByTicket(Long ticketId);

    void respond(Long suggestionId, boolean accepted);

    record SuggestionView(Long id, Long ticketId, Long articleId, String articleTitle,
                          String articleSnippet, BigDecimal score, Boolean accepted, Instant createdAt) {}
}
