package com.maia.agent.infrastructure.adapter.in.web;

import com.maia.agent.application.exception.ConcurrentUpdateException;
import com.maia.agent.application.exception.InvalidReviewException;
import com.maia.agent.application.port.in.ReviewAgentDecisionUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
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

    @ExceptionHandler(ConcurrentUpdateException.class)
    ProblemDetail onConcurrentUpdate(ConcurrentUpdateException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "El ticket cambio mientras se revisaba. Intenta de nuevo.");
    }

    record ReviewRequest(@NotNull ReviewAction action, Long categoryId, Long priorityId) {

        enum ReviewAction { CONFIRMED, CORRECTED }
    }
}
