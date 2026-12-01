package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.domain.model.AssignmentEndReason;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Asignacion de un ticket: la firma una decision del agente o la persona que la hizo, nunca ambas. */
@Entity
@Table(name = "ticket_assignment")
class TicketAssignmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ticket_assignment_id")
    private Long id;

    @Column(name = "ticket_id", nullable = false, updatable = false)
    private Long ticketId;

    @Column(name = "technician_id", nullable = false, updatable = false)
    private Long technicianId;

    @Column(name = "decision_id", insertable = true, updatable = false)
    private Long decisionId;

    @Column(name = "assigned_by", updatable = false)
    private Long assignedBy;

    @Column(name = "ticket_assignment_assigned_at", nullable = false, updatable = false)
    private Instant assignedAt;

    @Column(name = "ticket_assignment_ended_at")
    private Instant endedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "ticket_assignment_end_reason", length = 20)
    private AssignmentEndReason endReason;

    protected TicketAssignmentEntity() {
    }

    private TicketAssignmentEntity(Long ticketId, Long technicianId, Long decisionId, Long assignedBy,
                                   Instant assignedAt) {
        this.ticketId = ticketId;
        this.technicianId = technicianId;
        this.decisionId = decisionId;
        this.assignedBy = assignedBy;
        this.assignedAt = assignedAt;
    }

    static TicketAssignmentEntity byAgent(Long ticketId, Long technicianId, Long decisionId, Instant assignedAt) {
        return new TicketAssignmentEntity(ticketId, technicianId, decisionId, null, assignedAt);
    }

    static TicketAssignmentEntity byUser(Long ticketId, Long technicianId, Long assignedBy, Instant assignedAt) {
        return new TicketAssignmentEntity(ticketId, technicianId, null, assignedBy, assignedAt);
    }

    void close(Instant endedAt, AssignmentEndReason reason) {
        if (this.endedAt != null) {
            throw new IllegalStateException("La asignacion " + id + " ya estaba cerrada");
        }
        this.endedAt = endedAt;
        this.endReason = reason;
    }

    Long getId() {
        return id;
    }

    Long getTechnicianId() {
        return technicianId;
    }

    Instant getAssignedAt() {
        return assignedAt;
    }
}
