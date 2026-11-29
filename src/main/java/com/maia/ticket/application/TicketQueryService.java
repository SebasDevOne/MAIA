package com.maia.ticket.application;

import com.maia.shared.error.NotFoundException;
import com.maia.shared.security.CurrentUser;
import com.maia.shared.security.Role;
import com.maia.shared.web.PageParams;
import com.maia.shared.web.Paged;
import com.maia.ticket.application.port.out.TicketReadPort;
import com.maia.ticket.application.port.out.TicketWorkflowPort;
import com.maia.ticket.domain.model.TicketActions;
import com.maia.ticket.domain.model.TicketDetail;
import com.maia.ticket.domain.model.TicketFilter;
import com.maia.ticket.domain.model.TicketHistoryEntry;
import com.maia.ticket.domain.model.TicketSummary;
import com.maia.ticket.domain.model.TicketView;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta de tickets. Aqui vive la regla de visibilidad: lo que alguien no puede ver responde 404. */
@Service
public class TicketQueryService {

    private static final Set<String> ASSIGNABLE =
            Set.of("IN_TRIAGE", "ASSIGNED", "IN_PROGRESS", "ESCALATED", "REOPENED");

    private final TicketReadPort tickets;
    private final TicketWorkflowPort workflow;

    public TicketQueryService(TicketReadPort tickets, TicketWorkflowPort workflow) {
        this.tickets = tickets;
        this.workflow = workflow;
    }

    @Transactional(readOnly = true)
    public Paged<TicketSummary> search(TicketFilter filter, PageParams page) {
        return tickets.search(filter, page);
    }

    /** El ticket, solo si el usuario puede verlo: supervisores todos, el solicitante los suyos, el tecnico los que atiende. */
    @Transactional(readOnly = true)
    public TicketDetail requireVisible(long ticketId, CurrentUser viewer) {
        return tickets.findActive(ticketId)
                .filter(ticket -> canSee(ticket, viewer))
                .orElseThrow(() -> new NotFoundException("No se encontro el ticket " + ticketId));
    }

    @Transactional(readOnly = true)
    public TicketView view(long ticketId, CurrentUser viewer) {
        TicketDetail ticket = requireVisible(ticketId, viewer);
        return new TicketView(ticket, actions(ticket, viewer));
    }

    @Transactional(readOnly = true)
    public List<TicketHistoryEntry> history(long ticketId, CurrentUser viewer) {
        requireVisible(ticketId, viewer);
        return tickets.history(ticketId);
    }

    private static boolean canSee(TicketDetail ticket, CurrentUser viewer) {
        return switch (viewer.role()) {
            case ADMIN, SUPERVISOR -> true;
            case CUSTOMER -> Objects.equals(ticket.requester().id(), viewer.id());
            case TECHNICIAN -> ticket.technician() != null && Objects.equals(ticket.technician().id(), viewer.id());
        };
    }

    private TicketActions actions(TicketDetail ticket, CurrentUser viewer) {
        String status = ticket.status();
        List<String> statuses = switch (viewer.role()) {
            case TECHNICIAN -> workflow.allowedTargets(status, Role.TECHNICIAN.name());
            // Las otras transiciones del administrador ocurren al asignar un tecnico
            case ADMIN -> workflow.allowedTargets(status, Role.ADMIN.name()).stream()
                    .filter("REOPENED"::equals).toList();
            case SUPERVISOR, CUSTOMER -> List.of();
        };
        boolean open = !status.equals("RESOLVED") && !status.equals("CLOSED");
        boolean canAssign = viewer.is(Role.ADMIN) && ASSIGNABLE.contains(status) && !ticket.requiresReview()
                && ticket.categoryId() != null && ticket.priorityId() != null;
        return new TicketActions(statuses, viewer.supervises() && open, canAssign, !status.equals("CLOSED"),
                !viewer.is(Role.CUSTOMER) && !status.equals("CLOSED"), !viewer.is(Role.CUSTOMER));
    }
}
