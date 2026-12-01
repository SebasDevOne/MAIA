package com.maia.ticket.infrastructure.adapter.in.web;

import com.maia.agent.application.port.in.SolutionSuggestionUseCase;
import com.maia.agent.application.port.in.SolutionSuggestionUseCase.SuggestionView;
import com.maia.shared.error.NotFoundException;
import com.maia.shared.security.CurrentUser;
import com.maia.ticket.application.TicketQueryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HU-13: sugerencias para quien atiende el ticket. El tecnico solo las ve en los tickets que tiene a su cargo. */
@RestController
@RequestMapping("/api/tickets/{ticketId}/suggestions")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR', 'TECHNICIAN')")
class TicketSuggestionsController {

    private final TicketQueryService tickets;
    private final SolutionSuggestionUseCase suggestions;

    TicketSuggestionsController(TicketQueryService tickets, SolutionSuggestionUseCase suggestions) {
        this.tickets = tickets;
        this.suggestions = suggestions;
    }

    @GetMapping
    List<SuggestionView> list(@PathVariable long ticketId, Authentication authentication) {
        requireAccess(ticketId, authentication);
        return suggestions.findByTicket(ticketId);
    }

    @PostMapping
    List<SuggestionView> generate(@PathVariable long ticketId, Authentication authentication) {
        requireAccess(ticketId, authentication);
        return suggestions.generateForTicket(ticketId);
    }

    @PutMapping("/{suggestionId}")
    void respond(@PathVariable long ticketId, @PathVariable long suggestionId,
                 @Valid @RequestBody ResponseRequest request, Authentication authentication) {
        requireAccess(ticketId, authentication);
        // La sugerencia debe ser de este ticket: de lo contrario se podria responder la de un ticket ajeno
        if (suggestions.findByTicket(ticketId).stream().noneMatch(s -> s.id() == suggestionId)) {
            throw new NotFoundException("Sugerencia " + suggestionId + " no encontrada en el ticket");
        }
        suggestions.respond(suggestionId, request.accepted());
    }

    private void requireAccess(long ticketId, Authentication authentication) {
        tickets.requireVisible(ticketId, CurrentUser.from(authentication));
    }

    record ResponseRequest(@NotNull(message = "Indica si la sugerencia sirvio") Boolean accepted) {
    }
}
