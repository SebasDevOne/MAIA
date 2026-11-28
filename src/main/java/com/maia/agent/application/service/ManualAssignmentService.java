package com.maia.agent.application.service;

import com.maia.agent.application.exception.ManualAssignmentRejectedException;
import com.maia.agent.application.exception.TechnicianNotFoundException;
import com.maia.agent.application.exception.TicketNotFoundException;
import com.maia.agent.application.port.in.AssignTicketManuallyUseCase;
import com.maia.agent.application.port.out.AssignmentPort;
import com.maia.agent.application.port.out.StatusHistoryPort;
import com.maia.agent.application.port.out.StatusTransitionPort;
import com.maia.agent.application.port.out.TechnicianPort;
import com.maia.agent.application.port.out.TicketPort;
import com.maia.agent.application.port.out.UnitOfWorkPort;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.TechnicianWorkload;
import com.maia.agent.domain.model.TicketStatus;
import java.time.Clock;

/**
 * Asignacion manual tras la revision humana. Se exige que el tecnico este activo, disponible y con cupo; la
 * especialidad y el nivel no se exigen, porque elegir a alguien distinto es una decision del administrador.
 */
public class ManualAssignmentService implements AssignTicketManuallyUseCase {

    private static final String REASON = "Asignacion manual";

    private final TicketPort tickets;
    private final TechnicianPort technicians;
    private final AssignmentPort assignments;
    private final StatusTransitionPort transitions;
    private final StatusHistoryPort history;
    private final UnitOfWorkPort unitOfWork;
    private final Clock clock;

    public ManualAssignmentService(TicketPort tickets, TechnicianPort technicians, AssignmentPort assignments,
                                   StatusTransitionPort transitions, StatusHistoryPort history,
                                   UnitOfWorkPort unitOfWork, Clock clock) {
        this.tickets = tickets;
        this.technicians = technicians;
        this.assignments = assignments;
        this.transitions = transitions;
        this.history = history;
        this.unitOfWork = unitOfWork;
        this.clock = clock;
    }

    @Override
    public void assign(Long ticketId, Long technicianId, Long adminId) {
        unitOfWork.inTransaction(() -> {
            // El bloqueo del ticket evita que dos administradores lo asignen a la vez
            AgentTicket ticket = tickets.findByIdForUpdate(ticketId)
                    .orElseThrow(() -> new TicketNotFoundException(ticketId));
            requireAssignable(ticket);
            requireAvailable(technicianId);

            TicketStatus previous = ticket.status();
            assignments.createManual(ticketId, technicianId, adminId, clock.instant());
            history.recordByUser(ticketId, previous, TicketStatus.ASSIGNED, adminId, REASON);
            ticket.moveTo(TicketStatus.ASSIGNED);
            tickets.save(ticket);
            return null;
        });
    }

    private void requireAssignable(AgentTicket ticket) {
        if (!ticket.active() || ticket.status() != TicketStatus.IN_TRIAGE
                || !transitions.isAllowedForAdmin(ticket.status(), TicketStatus.ASSIGNED)) {
            throw new ManualAssignmentRejectedException(
                    "Solo se puede asignar a mano un ticket activo en IN_TRIAGE (estado actual: "
                            + ticket.status() + ")");
        }
        if (ticket.requiresReview()) {
            throw new ManualAssignmentRejectedException("El ticket tiene una revision pendiente");
        }
        if (!ticket.isClassified()) {
            throw new ManualAssignmentRejectedException("El ticket no tiene categoria y prioridad");
        }
        if (assignments.findCurrent(ticket.id()).isPresent()) {
            throw new ManualAssignmentRejectedException("El ticket ya tiene un tecnico asignado");
        }
    }

    private void requireAvailable(Long technicianId) {
        TechnicianWorkload workload = technicians.lockWorkload(technicianId)
                .orElseThrow(() -> new TechnicianNotFoundException(technicianId));
        if (!workload.active() || !workload.available()) {
            throw new ManualAssignmentRejectedException("El tecnico " + technicianId + " no esta disponible");
        }
        if (!workload.hasCapacity()) {
            throw new ManualAssignmentRejectedException("El tecnico " + technicianId + " ya tiene "
                    + workload.currentLoad() + " de " + workload.maxCapacity() + " tickets");
        }
    }
}
