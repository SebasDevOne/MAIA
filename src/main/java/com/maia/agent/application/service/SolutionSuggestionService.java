package com.maia.agent.application.service;

import com.maia.agent.application.exception.SuggestionNotFoundException;
import com.maia.agent.application.exception.TicketNotFoundException;
import com.maia.agent.application.port.in.SolutionSuggestionUseCase;
import com.maia.agent.application.port.out.SolutionSearchPort;
import com.maia.agent.application.port.out.SolutionSearchPort.ArticleMatch;
import com.maia.agent.application.port.out.SuggestionPort;
import com.maia.agent.application.port.out.TicketPort;
import com.maia.agent.application.port.out.UnitOfWorkPort;
import com.maia.agent.domain.model.AgentTicket;
import java.util.List;

/** HU-13: genera y gestiona sugerencias de soluciones historicas para un ticket. */
public class SolutionSuggestionService implements SolutionSuggestionUseCase {

    private static final int MAX_SUGGESTIONS = 5;

    private final TicketPort ticketPort;
    private final SolutionSearchPort searchPort;
    private final SuggestionPort suggestionPort;
    private final UnitOfWorkPort unitOfWork;

    public SolutionSuggestionService(TicketPort ticketPort, SolutionSearchPort searchPort,
                                     SuggestionPort suggestionPort, UnitOfWorkPort unitOfWork) {
        this.ticketPort = ticketPort;
        this.searchPort = searchPort;
        this.suggestionPort = suggestionPort;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public List<SuggestionView> generateForTicket(Long ticketId) {
        return unitOfWork.inTransaction(() -> {
            AgentTicket ticket = ticketPort.findById(ticketId)
                    .orElseThrow(() -> new TicketNotFoundException(ticketId));
            String queryText = buildQuery(ticket);
            if (queryText.isBlank()) {
                return List.of();
            }
            List<ArticleMatch> matches = searchPort.searchByText(queryText, ticket.categoryId(), MAX_SUGGESTIONS);
            for (ArticleMatch match : matches) {
                suggestionPort.saveArticleSuggestion(ticketId, match.articleId(), match.score());
            }
            return suggestionPort.findByTicket(ticketId);
        });
    }

    @Override
    public List<SuggestionView> findByTicket(Long ticketId) {
        return suggestionPort.findByTicket(ticketId);
    }

    @Override
    public void respond(Long suggestionId, boolean accepted) {
        boolean updated = suggestionPort.respond(suggestionId, accepted);
        if (!updated) {
            throw new SuggestionNotFoundException(suggestionId);
        }
    }

    private static String buildQuery(AgentTicket ticket) {
        StringBuilder sb = new StringBuilder();
        if (ticket.title() != null) {
            sb.append(ticket.title());
        }
        if (ticket.description() != null) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(ticket.description());
        }
        return sb.toString().strip();
    }
}
