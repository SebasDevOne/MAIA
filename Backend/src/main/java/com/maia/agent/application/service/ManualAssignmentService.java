package com.maia.agent.application.service;

import com.maia.agent.application.exception.ManualAssignmentRejectedException;
import com.maia.agent.application.exception.TechnicianNotFoundException;
import com.maia.agent.application.exception.TicketNotFoundException;
import com.maia.agent.application.port.in.AssignTicketManuallyUseCase;
import com.maia.agent.application.port.out.AssignmentPort;
import com.maia.agent.application.port.out.AssignmentPort.CurrentAssignment;
import com.maia.agent.application.port.out.StatusHistoryPort;
import com.maia.agent.application.port.out.StatusTransitionPort;
import com.maia.agent.application.port.out.TechnicianPort;
import com.maia.agent.application.port.out.TicketPort;
import com.maia.agent.application.port.out.UnitOfWorkPort;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.AssignmentEndReason;
import com.maia.agent.domain.model.TechnicianWorkload;
import com.maia.agent.domain.model.TicketStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;

/**
 * Asignacion manual: despues de la revision humana (IN_TRIAGE) o para reasignar un ticket que ya esta en atencion,
 * por ejemplo tras un HANDOFF (HU-16). Se exige que el tecnico este activo, disponible y con cupo; la especialidad y
 * el nivel no se exigen, porque elegir a alguien distinto es una decision del administrador.
 */
public class ManualAssignmentService implements AssignTicketManuallyUseCase {

    private static final String REASON = "Asignacion manual";
    private static final String REASSIGN_REASON = "Reasignacion manual";

    /** Estados en los que un humano puede cambiar de tecnico sin devolver el ticket al triage. */
    private static final Set<TicketStatus> REASSIGNABLE = Set.of(TicketStatus.ASSIGNED, TicketStatus.ESCALATED,
            TicketStatus.IN_PROGRESS, TicketStatus.REOPENED);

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
            Optional<CurrentAssignment> current = assignments.findCurrent(ticketId);
            requireAssignable(ticket, technicianId, current);
            requireAvailable(technicianId);

            Instant now = clock.instant();
            current.ifPresent(assignment -> assignments.close(assignment.id(), now, AssignmentEndReason.REASSIGNED));
            assignments.createManual(ticketId, technicianId, adminId, now);

            // Un ticket recien revisado o ya en progreso pasa a ASSIGNED; los demas conservan su estado
            TicketStatus previous = ticket.status();
            if (previous == TicketStatus.IN_TRIAGE || previous == TicketStatus.IN_PROGRESS) {
                history.recordByUser(ticketId, previous, TicketStatus.ASSIGNED, adminId,
                        current.isPresent() ? REASSIGN_REASON : REASON);
                ticket.moveTo(TicketStatus.ASSIGNED);
                tickets.save(ticket);
            }
            return null;
        });
    }

    private void requireAssignable(AgentTicket ticket, Long technicianId, Optional<CurrentAssignment> current) {
        boolean fromTriage = ticket.status() == TicketStatus.IN_TRIAGE;
        if (!ticket.active() || !(fromTriage || REASSIGNABLE.contains(ticket.status()))) {
            throw new ManualAssignmentRejectedException(
                    "Solo se puede asignar a mano un ticket activo en IN_TRIAGE o en atencion (estado actual: "
                            + ticket.status() + ")");
        }
        boolean changesStatus = fromTriage || ticket.status() == TicketStatus.IN_PROGRESS;
        if (changesStatus && !transitions.isAllowedForAdmin(ticket.status(), TicketStatus.ASSIGNED)) {
            throw new ManualAssignmentRejectedException(
                    "El catalogo de estados no permite asignar un ticket en " + ticket.status());
        }
        if (ticket.requiresReview()) {
            throw new ManualAssignmentRejectedException("El ticket tiene una revision pendiente");
        }
        if (!ticket.isClassified()) {
            throw new ManualAssignmentRejectedException("El ticket no tiene categoria y prioridad");
        }
        if (current.isPresent() && (fromTriage || current.get().technicianId() == technicianId)) {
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
