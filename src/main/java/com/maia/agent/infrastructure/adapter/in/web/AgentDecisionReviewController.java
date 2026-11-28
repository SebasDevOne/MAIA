package com.maia.agent.infrastructure.adapter.in.web;

import com.maia.agent.application.exception.ConcurrentUpdateException;
import com.maia.agent.application.exception.DecisionNotFoundException;
import com.maia.agent.application.exception.DecisionNotPendingException;
import com.maia.agent.application.exception.InvalidReviewException;
import com.maia.agent.application.port.in.ReviewAgentDecisionUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HU-11: revision humana de decisiones del agente con baja confianza. */
@RestController
@RequestMapping("/api/agent/decisions")
@PreAuthorize("hasRole('ADMIN')")
class AgentDecisionReviewController {

    private final ReviewAgentDecisionUseCase reviewUseCase;

    AgentDecisionReviewController(ReviewAgentDecisionUseCase reviewUseCase) {
        this.reviewUseCase = reviewUseCase;
    }

    @PutMapping("/{id}/review")
    void review(@PathVariable Long id, @Valid @RequestBody ReviewRequest request,
                @AuthenticationPrincipal Jwt jwt) {
        Long reviewerId = Long.valueOf(jwt.getSubject());
        switch (request.action()) {
            case CONFIRMED -> reviewUseCase.confirm(id, reviewerId);
            case CORRECTED -> {
                if (request.categoryId() == null) {
                    throw new InvalidReviewException("categoryId es obligatorio para CORRECTED");
                }
                reviewUseCase.correct(id, reviewerId, request.categoryId(), request.priorityId());
            }
        }
    }

    @ExceptionHandler(DecisionNotFoundException.class)
    ResponseEntity<Map<String, String>> handleNotFound(DecisionNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(DecisionNotPendingException.class)
    ResponseEntity<Map<String, String>> handleConflict(DecisionNotPendingException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(ConcurrentUpdateException.class)
    ResponseEntity<Map<String, String>> handleConcurrentUpdate(ConcurrentUpdateException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", "El ticket cambio mientras se revisaba. Intenta de nuevo."));
    }

    @ExceptionHandler(InvalidReviewException.class)
    ResponseEntity<Map<String, String>> handleBadRequest(InvalidReviewException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    record ReviewRequest(@NotNull ReviewAction action, Long categoryId, Long priorityId) {

        enum ReviewAction { CONFIRMED, CORRECTED }
    }
}
