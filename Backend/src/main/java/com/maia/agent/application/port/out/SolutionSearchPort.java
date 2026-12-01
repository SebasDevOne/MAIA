package com.maia.agent.application.port.out;

import java.math.BigDecimal;
import java.util.List;

/** Busqueda full-text en la base de conocimiento (solution_article) y en los tickets resueltos. */
public interface SolutionSearchPort {

    record ArticleMatch(Long articleId, String title, String snippet, BigDecimal score) {}

    List<ArticleMatch> searchByText(String queryText, Long categoryId, int limit);

    record TicketMatch(Long ticketId, BigDecimal score) {}

    /** Tickets resueltos o cerrados, con solucion escrita, parecidos al texto. Excluye el ticket consultado. */
    List<TicketMatch> searchResolvedTickets(String queryText, Long categoryId, Long excludedTicketId, int limit);
}
