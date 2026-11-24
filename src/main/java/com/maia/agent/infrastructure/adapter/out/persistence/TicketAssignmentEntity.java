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

/** Asignacion del agente: decision_id siempre presente, assigned_by (asignacion manual) no se mapea. */
@Entity
@Table(name = "ticket_assignment")
class TicketAssignmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_id", nullable = false, updatable = false)
    private Long ticketId;

    @Column(name = "technician_id", nullable = false, updatable = false)
    private Long technicianId;

    @Column(name = "decision_id", insertable = true, updatable = false)
    private Long decisionId;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private Instant assignedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "end_reason", length = 20)
    private AssignmentEndReason endReason;

    protected TicketAssignmentEntity() {
    }

    TicketAssignmentEntity(Long ticketId, Long technicianId, Long decisionId, Instant assignedAt) {
        this.ticketId = ticketId;
        this.technicianId = technicianId;
        this.decisionId = decisionId;
        this.assignedAt = assignedAt;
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
