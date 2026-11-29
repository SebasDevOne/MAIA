package com.maia.agent.application.port.in;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * HU-13: sugerencia de soluciones historicas: articulos de la base de conocimiento y tickets ya resueltos.
 */
public interface SolutionSuggestionUseCase {

    List<SuggestionView> generateForTicket(Long ticketId);

    List<SuggestionView> findByTicket(Long ticketId);

    void respond(Long suggestionId, boolean accepted);

    /**
     * Cada sugerencia tiene una sola fuente: articleId (articulo) o similarTicketId (ticket resuelto). title y snippet
     * son el titulo del articulo y su contenido, o el titulo del ticket y su solucion.
     */
    record SuggestionView(Long id, Long ticketId, Long articleId, Long similarTicketId, String title,
                          String snippet, BigDecimal score, Boolean accepted, Instant createdAt) {}
}
