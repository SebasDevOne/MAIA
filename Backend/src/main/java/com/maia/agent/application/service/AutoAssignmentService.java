package com.maia.agent.application.service;

import com.maia.agent.application.port.out.AssignmentPort;
import com.maia.agent.application.port.out.DecisionLogPort;
import com.maia.agent.application.port.out.DecisionLogPort.AgentDecisionRecord;
import com.maia.agent.application.service.TechnicianAllocator.Allocation;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.DecisionType;
import com.maia.agent.domain.model.ReviewStatus;
import com.maia.agent.domain.model.TechnicianCandidate;
import com.maia.agent.domain.model.TicketStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * HU-12: asignacion automatica despues de un triage confiable, dentro de la misma transaccion.
 * Con tecnico: asignacion con decision_id, ASSIGNED con historial y decision ASSIGNMENT.
 * Sin tecnico elegible: el ticket queda sin asignar, requires_review = true y la decision explica el motivo.
 */
public class AutoAssignmentService implements PostTriageAssignment {

    /** Regla deterministica: confianza total. */
    static final BigDecimal RULE_CONFIDENCE = BigDecimal.ONE;

    private final TechnicianAllocator allocator;
    private final AssignmentPort assignments;
    private final DecisionLogPort decisionLog;
    private final AgentStatusChanger statusChanger;
    private final Clock clock;

    public AutoAssignmentService(TechnicianAllocator allocator, AssignmentPort assignments, DecisionLogPort decisionLog,
                                 AgentStatusChanger statusChanger, Clock clock) {
        this.allocator = allocator;
        this.assignments = assignments;
        this.decisionLog = decisionLog;
        this.statusChanger = statusChanger;
        this.clock = clock;
    }

    @Override
    public boolean assignAfterTriage(AgentTicket ticket) {
        Optional<Allocation> allocation =
                allocator.allocate(ticket.categoryId(), ticket.requiredSupportLevel(), Set.of());
        if (allocation.isPresent()) {
            assign(ticket, allocation.get());
            return true;
        }
        leaveUnassigned(ticket);
        return false;
    }

    private void assign(AgentTicket ticket, Allocation allocation) {
        TechnicianCandidate technician = allocation.technician();
        Map<String, Object> payload = assignmentPayload(ticket, allocation);
        String justification = "Asignado al tecnico " + technician.technicianId() + ": carga "
                + technician.currentLoad() + "/" + technician.maxCapacity() + ", nivel " + technician.supportLevel()
                + ", skill " + technician.skillLevel() + ". Criterio: menor carga, luego mayor skill y menor id ("
                + allocation.withCapacityCount() + " con capacidad de " + allocation.eligibleCount()
                + " elegibles para la categoria " + ticket.categoryId() + " y nivel >= "
                + ticket.requiredSupportLevel() + ").";

        Long decisionId = decisionLog.record(new AgentDecisionRecord(ticket.id(), DecisionType.ASSIGNMENT,
                justification, RULE_CONFIDENCE, ReviewStatus.NOT_REQUIRED, payload));
        assignments.create(ticket.id(), technician.technicianId(), decisionId, clock.instant());
        statusChanger.change(ticket, TicketStatus.ASSIGNED, decisionId, "Asignacion automatica");
    }

    private void leaveUnassigned(AgentTicket ticket) {
        ticket.flagForReview();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("categoryId", ticket.categoryId());
        payload.put("requiredSupportLevel", ticket.requiredSupportLevel());
        payload.put("technicianId", null);
        payload.put("reason", "NO_ELIGIBLE_TECHNICIAN");
        String justification = "Sin tecnico elegible: ninguno cumple a la vez usuario activo y disponible, skill "
                + "activo en la categoria " + ticket.categoryId() + ", nivel de soporte >= "
                + ticket.requiredSupportLevel() + " y carga menor que su capacidad. El ticket queda sin asignar "
                + "y pasa a revision humana.";
        decisionLog.record(new AgentDecisionRecord(ticket.id(), DecisionType.ASSIGNMENT, justification,
                RULE_CONFIDENCE, ReviewStatus.PENDING, payload));
    }

    static Map<String, Object> assignmentPayload(AgentTicket ticket, Allocation allocation) {
        TechnicianCandidate technician = allocation.technician();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("technicianId", technician.technicianId());
        payload.put("technicianLoad", technician.currentLoad());
        payload.put("technicianCapacity", technician.maxCapacity());
        payload.put("technicianSupportLevel", technician.supportLevel());
        payload.put("technicianSkillLevel", technician.skillLevel());
        payload.put("eligibleCount", allocation.eligibleCount());
        payload.put("categoryId", ticket.categoryId());
        payload.put("requiredSupportLevel", ticket.requiredSupportLevel());
        return payload;
    }
}
