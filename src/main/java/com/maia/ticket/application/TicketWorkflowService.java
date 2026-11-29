package com.maia.ticket.application;

import com.maia.shared.error.BadRequestException;
import com.maia.shared.error.ConflictException;
import com.maia.shared.error.ForbiddenException;
import com.maia.shared.event.TicketPriorityChangedEvent;
import com.maia.shared.security.CurrentUser;
import com.maia.shared.security.Role;
import com.maia.ticket.application.port.out.TicketReadPort;
import com.maia.ticket.application.port.out.TicketWorkflowPort;
import com.maia.ticket.application.port.out.TicketWorkflowPort.LockedTicket;
import com.maia.ticket.application.port.out.TicketWorkflowPort.PriorityOption;
import com.maia.ticket.domain.model.TicketComment;
import com.maia.ticket.domain.model.TicketView;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** HU-09: comentarios, cambios de estado y cambio de prioridad hechos por personas. */
@Service
public class TicketWorkflowService {

    private static final int MIN_SOLUTION = 10;

    private final TicketQueryService queries;
    private final TicketReadPort reads;
    private final TicketWorkflowPort workflow;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public TicketWorkflowService(TicketQueryService queries, TicketReadPort reads, TicketWorkflowPort workflow,
                                 ApplicationEventPublisher events, Clock clock) {
        this.queries = queries;
        this.reads = reads;
        this.workflow = workflow;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public TicketView changeStatus(long ticketId, CurrentUser user, String target, String solution, String reason) {
        if (!user.is(Role.TECHNICIAN) && !user.is(Role.ADMIN)) {
            throw new ForbiddenException("Solo el tecnico asignado o un administrador cambian el estado");
        }
        LockedTicket ticket = lockVisible(ticketId, user);
        boolean reopening = user.is(Role.ADMIN);
        if ((reopening && !"REOPENED".equals(target))
                || !workflow.allowedTargets(ticket.status(), user.role().name()).contains(target)) {
            throw new ConflictException("No se puede pasar de " + ticket.status() + " a " + target + " con tu rol");
        }
        String note = blankToNull(reason);
        String answer = blankToNull(solution);
        if (target.equals("RESOLVED") && (answer == null || answer.length() < MIN_SOLUTION)) {
            throw new BadRequestException("Describe la solucion con al menos " + MIN_SOLUTION + " caracteres",
                    "solution");
        }
        if (target.equals("REOPENED") && note == null) {
            throw new BadRequestException("Indica el motivo de la reapertura", "reason");
        }

        Instant now = clock.instant();
        workflow.changeStatus(ticketId, ticket.status(), target, user.id(), note, now);
        switch (target) {
            case "IN_PROGRESS" -> workflow.markFirstResponse(ticketId, now);
            case "RESOLVED" -> workflow.resolve(ticketId, answer, now);
            case "CLOSED" -> workflow.close(ticketId, now);
            case "REOPENED" -> workflow.reopen(ticketId, user.id(), now);
            default -> {
                // El catalogo no da otras transiciones a estos actores
            }
        }
        return queries.view(ticketId, user);
    }

    /** El agente recalcula el SLA cuando la transaccion confirma. */
    @Transactional
    public TicketView changePriority(long ticketId, CurrentUser user, long priorityId, String reason) {
        if (!user.supervises()) {
            throw new ForbiddenException("Solo un supervisor o un administrador cambian la prioridad");
        }
        LockedTicket ticket = lockVisible(ticketId, user);
        if (ticket.status().equals("RESOLVED") || ticket.status().equals("CLOSED")) {
            throw new ConflictException("No se cambia la prioridad de un ticket resuelto o cerrado");
        }
        PriorityOption priority = workflow.findPriority(priorityId)
                .orElseThrow(() -> new BadRequestException("La prioridad " + priorityId + " no existe", "priorityId"));
        if (ticket.priorityId() == null || ticket.priorityId() != priorityId) {
            Instant now = clock.instant();
            workflow.changePriority(ticketId, priorityId, now);
            String note = blankToNull(reason);
            workflow.addComment(ticketId, user.id(), "Prioridad cambiada de "
                    + (ticket.priority() == null ? "sin prioridad" : ticket.priority()) + " a " + priority.name()
                    + (note == null ? "" : ": " + note), true, now);
            events.publishEvent(new TicketPriorityChangedEvent(ticketId));
        }
        return queries.view(ticketId, user);
    }

    @Transactional(readOnly = true)
    public List<TicketComment> comments(long ticketId, CurrentUser user) {
        queries.requireVisible(ticketId, user);
        return reads.comments(ticketId, !user.is(Role.CUSTOMER));
    }

    @Transactional
    public TicketComment comment(long ticketId, CurrentUser user, String content, boolean internal) {
        if (internal && user.is(Role.CUSTOMER)) {
            throw new ForbiddenException("Un solicitante no puede escribir notas internas");
        }
        LockedTicket ticket = lockVisible(ticketId, user);
        if (ticket.status().equals("CLOSED")) {
            throw new ConflictException("El ticket esta cerrado y no admite comentarios");
        }
        return workflow.addComment(ticketId, user.id(), content, internal, clock.instant());
    }

    /** Primero se bloquea y despues se comprueba el acceso, para no decidir con una asignacion que ya cambio. */
    private LockedTicket lockVisible(long ticketId, CurrentUser user) {
        var locked = workflow.lock(ticketId);
        queries.requireVisible(ticketId, user);
        return locked.orElseThrow();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
