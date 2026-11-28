package com.maia.agent.application.port.out;

import com.maia.agent.application.port.in.SolutionSuggestionUseCase.SuggestionView;
import java.math.BigDecimal;
import java.util.List;

/** Persistencia de sugerencias de solucion (solution_suggestion). */
public interface SuggestionPort {

    Long saveArticleSuggestion(Long ticketId, Long articleId, BigDecimal score);

    List<SuggestionView> findByTicket(Long ticketId);

    /** @return true si la sugerencia existia y fue actualizada. */
    boolean respond(Long suggestionId, boolean accepted);
}
