package com.maia.agent.infrastructure.adapter.in.web;

import com.maia.agent.application.exception.ConcurrentUpdateException;
import com.maia.agent.application.exception.ManualAssignmentRejectedException;
import com.maia.agent.application.exception.TechnicianNotFoundException;
import com.maia.agent.application.exception.TicketNotFoundException;
import com.maia.agent.application.port.in.AssignTicketManuallyUseCase;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Asignacion manual de un ticket despues de la revision humana. Solo ADMIN. */
@RestController
@RequestMapping("/api/agent/tickets")
@PreAuthorize("hasRole('ADMIN')")
class ManualAssignmentController {

    private final AssignTicketManuallyUseCase assignment;

    ManualAssignmentController(AssignTicketManuallyUseCase assignment) {
        this.assignment = assignment;
    }

    @PostMapping("/{ticketId}/assignment")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void assign(@PathVariable Long ticketId, @Valid @RequestBody ManualAssignmentRequest request,
                @AuthenticationPrincipal Jwt jwt) {
        assignment.assign(ticketId, request.technicianId(), Long.valueOf(jwt.getSubject()));
    }

    @ExceptionHandler({TicketNotFoundException.class, TechnicianNotFoundException.class})
    ProblemDetail onNotFound(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(ManualAssignmentRejectedException.class)
    ProblemDetail onRejected(ManualAssignmentRejectedException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(ConcurrentUpdateException.class)
    ProblemDetail onConcurrentUpdate(ConcurrentUpdateException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "El ticket cambio mientras se asignaba. Intenta de nuevo.");
    }
}
