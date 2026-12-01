package com.maia.agent.application.service;

import com.maia.agent.application.exception.SuggestionNotFoundException;
import com.maia.agent.application.exception.TicketNotFoundException;
import com.maia.agent.application.port.in.ReadAgentSettingsUseCase;
import com.maia.agent.application.port.in.SolutionSuggestionUseCase;
import com.maia.agent.application.port.out.SolutionSearchPort;
import com.maia.agent.application.port.out.SolutionSearchPort.ArticleMatch;
import com.maia.agent.application.port.out.SolutionSearchPort.TicketMatch;
import com.maia.agent.application.port.out.SuggestionPort;
import com.maia.agent.application.port.out.TicketPort;
import com.maia.agent.application.port.out.UnitOfWorkPort;
import com.maia.agent.domain.model.AgentTicket;
import java.math.BigDecimal;
import java.util.List;

/** HU-13: genera y gestiona sugerencias de soluciones historicas para un ticket. */
public class SolutionSuggestionService implements SolutionSuggestionUseCase {

    private final TicketPort ticketPort;
    private final SolutionSearchPort searchPort;
    private final SuggestionPort suggestionPort;
    private final ReadAgentSettingsUseCase settings;
    private final UnitOfWorkPort unitOfWork;

    public SolutionSuggestionService(TicketPort ticketPort, SolutionSearchPort searchPort,
                                     SuggestionPort suggestionPort, ReadAgentSettingsUseCase settings,
                                     UnitOfWorkPort unitOfWork) {
        this.ticketPort = ticketPort;
        this.searchPort = searchPort;
        this.suggestionPort = suggestionPort;
        this.settings = settings;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public List<SuggestionView> generateForTicket(Long ticketId) {
        return unitOfWork.inTransaction(() -> {
            // Con el ticket bloqueado, dos generaciones simultaneas no duplican sugerencias
            AgentTicket ticket = ticketPort.findByIdForUpdate(ticketId)
                    .orElseThrow(() -> new TicketNotFoundException(ticketId));
            String queryText = buildQuery(ticket);
            if (queryText.isBlank()) {
                return List.of();
            }
            List<ArticleMatch> matches = searchPort.searchByText(queryText, ticket.categoryId(),
                    settings.suggestionsMax());
            BigDecimal minScore = settings.suggestionMinScore();
            for (ArticleMatch match : matches) {
                if (match.score().compareTo(minScore) >= 0) {
                    suggestionPort.saveArticleSuggestion(ticketId, match.articleId(), match.score());
                }
            }
            for (TicketMatch match : searchPort.searchResolvedTickets(queryText, ticket.categoryId(), ticketId,
                    settings.suggestionsMax())) {
                if (match.score().compareTo(minScore) >= 0) {
                    suggestionPort.saveTicketSuggestion(ticketId, match.ticketId(), match.score());
                }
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
