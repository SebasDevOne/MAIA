package com.maia.agent.infrastructure.adapter.in.web;

import com.maia.agent.application.exception.SuggestionNotFoundException;
import com.maia.agent.application.exception.TicketNotFoundException;
import com.maia.agent.application.port.in.SolutionSuggestionUseCase;
import com.maia.agent.application.port.in.SolutionSuggestionUseCase.SuggestionView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** HU-13: sugerencia de soluciones historicas. Solo ADMIN. */
@RestController
@RequestMapping("/api/agent/suggestions")
@PreAuthorize("hasRole('ADMIN')")
class SolutionSuggestionsController {

    private final SolutionSuggestionUseCase suggestions;

    SolutionSuggestionsController(SolutionSuggestionUseCase suggestions) {
        this.suggestions = suggestions;
    }

    @PostMapping("/generate")
    List<SuggestionView> generate(@RequestParam Long ticketId) {
        return suggestions.generateForTicket(ticketId);
    }

    @GetMapping
    List<SuggestionView> byTicket(@RequestParam Long ticketId) {
        return suggestions.findByTicket(ticketId);
    }

    @PutMapping("/{id}/respond")
    void respond(@PathVariable Long id, @Valid @RequestBody RespondRequest request) {
        suggestions.respond(id, request.accepted());
    }

    @ExceptionHandler(TicketNotFoundException.class)
    ResponseEntity<Map<String, String>> handleTicketNotFound(TicketNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(SuggestionNotFoundException.class)
    ResponseEntity<Map<String, String>> handleSuggestionNotFound(SuggestionNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
    }

    record RespondRequest(@NotNull Boolean accepted) {}
}
