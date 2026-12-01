package com.maia.ticket.infrastructure.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.maia.shared.error.BadRequestException;
import com.maia.shared.security.CurrentUser;
import com.maia.shared.security.Role;
import com.maia.shared.web.PageParams;
import com.maia.ticket.application.TicketQueryService;
import com.maia.ticket.application.TicketWorkflowService;
import com.maia.ticket.domain.model.TicketActions;
import com.maia.ticket.domain.model.TicketComment;
import com.maia.ticket.domain.model.TicketDetail;
import com.maia.ticket.domain.model.TicketFilter;
import com.maia.ticket.domain.model.TicketHistoryEntry;
import com.maia.ticket.domain.model.TicketSummary;
import com.maia.ticket.domain.model.TicketView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Consulta y atencion de tickets (HU-05, HU-08 y HU-09). El acceso a cada ticket lo decide el caso de uso. */
@RestController
@RequestMapping("/api/tickets")
class TicketManagementController {

    private final TicketQueryService queries;
    private final TicketWorkflowService workflow;

    TicketManagementController(TicketQueryService queries, TicketWorkflowService workflow) {
        this.queries = queries;
        this.workflow = workflow;
    }

    /** Supervisores: todos los tickets. Tecnicos: solo los suyos, ordenados por prioridad y vencimiento. */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR', 'TECHNICIAN')")
    ResponseEntity<List<TicketSummary>> search(Authentication authentication,
            @RequestParam(required = false) String status, @RequestParam(required = false) String priority,
            @RequestParam(required = false) Long categoryId, @RequestParam(required = false) Long technicianId,
            @RequestParam(required = false) Boolean unassigned,
            @RequestParam(required = false) Boolean requiresReview,
            @RequestParam(required = false) Boolean atRisk, @RequestParam(required = false) Boolean breached,
            @RequestParam(required = false) String q, @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        CurrentUser user = CurrentUser.from(authentication);
        boolean technician = user.is(Role.TECHNICIAN);
        TicketFilter.Sort order = sort(sort, technician ? TicketFilter.Sort.PRIORITY : TicketFilter.Sort.RECENT);
        if (q != null && q.length() > 120) {
            throw new BadRequestException("La busqueda admite maximo 120 caracteres", "q");
        }
        TicketFilter filter = new TicketFilter(upper(status), upper(priority), categoryId, technicianId, unassigned,
                requiresReview, atRisk, breached, q == null || q.isBlank() ? null : q.strip(),
                technician ? user.id() : null, order);
        return queries.search(filter, new PageParams(page, size)).toResponse();
    }

    @GetMapping("/{id}")
    TicketResponse detail(@PathVariable long id, Authentication authentication) {
        return TicketResponse.from(queries.view(id, CurrentUser.from(authentication)));
    }

    @GetMapping("/{id}/history")
    List<TicketHistoryEntry> history(@PathVariable long id, Authentication authentication) {
        return queries.history(id, CurrentUser.from(authentication));
    }

    @GetMapping("/{id}/comments")
    List<TicketComment> comments(@PathVariable long id, Authentication authentication) {
        return workflow.comments(id, CurrentUser.from(authentication));
    }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    TicketComment comment(@PathVariable long id, @Valid @RequestBody CommentRequest request,
                          Authentication authentication) {
        return workflow.comment(id, CurrentUser.from(authentication), request.content(), request.internal());
    }

    @PutMapping("/{id}/status")
    TicketResponse changeStatus(@PathVariable long id, @Valid @RequestBody StatusRequest request,
                                Authentication authentication) {
        return TicketResponse.from(workflow.changeStatus(id, CurrentUser.from(authentication), request.status(),
                request.solution(), request.reason()));
    }

    @PutMapping("/{id}/priority")
    TicketResponse changePriority(@PathVariable long id, @Valid @RequestBody PriorityRequest request,
                                  Authentication authentication) {
        return TicketResponse.from(workflow.changePriority(id, CurrentUser.from(authentication),
                request.priorityId(), request.reason()));
    }

    private static String upper(String value) {
        return value == null || value.isBlank() ? null : value.strip().toUpperCase(Locale.ROOT);
    }

    private static TicketFilter.Sort sort(String value, TicketFilter.Sort fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return TicketFilter.Sort.valueOf(upper(value));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("El orden debe ser recent, priority o due", "sort");
        }
    }

    /** El detalle en el nivel raiz y las acciones permitidas en "actions". */
    record TicketResponse(@JsonUnwrapped TicketDetail ticket, TicketActions actions) {

        static TicketResponse from(TicketView view) {
            return new TicketResponse(view.ticket(), view.actions());
        }
    }

    record CommentRequest(
            @NotBlank(message = "El comentario es obligatorio")
            @Size(max = 5000, message = "El comentario admite maximo 5000 caracteres")
            @Pattern(regexp = "^[^\\x00]*$", message = "El comentario no puede contener caracteres nulos")
            String content,
            boolean internal) {

        CommentRequest {
            content = content == null ? null : content.strip();
        }
    }

    record StatusRequest(
            @NotBlank(message = "El estado es obligatorio") String status,
            @Size(max = 5000, message = "La solucion admite maximo 5000 caracteres")
            @Pattern(regexp = "^[^\\x00]*$", message = "La solucion no puede contener caracteres nulos")
            String solution,
            @Size(max = 250, message = "El motivo admite maximo 250 caracteres")
            @Pattern(regexp = "^[^\\x00]*$", message = "El motivo no puede contener caracteres nulos")
            String reason) {
    }

    record PriorityRequest(
            @NotNull(message = "La prioridad es obligatoria") Long priorityId,
            @Size(max = 250, message = "El motivo admite maximo 250 caracteres")
            @Pattern(regexp = "^[^\\x00]*$", message = "El motivo no puede contener caracteres nulos")
            String reason) {
    }
}
