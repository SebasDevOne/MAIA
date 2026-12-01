package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.DynamicUpdate;

/** ticket_sla. first_response_at y breached los mantiene el modulo de SLA (HU-14). */
@Entity
@Table(name = "ticket_sla")
@DynamicUpdate
class TicketSlaEntity {

    @Id
    @Column(name = "ticket_id")
    private Long ticketId;

    @Column(name = "ticket_sla_response_due_at", nullable = false)
    private Instant responseDueAt;

    @Column(name = "ticket_sla_resolution_due_at", nullable = false)
    private Instant resolutionDueAt;

    @Column(name = "ticket_sla_at_risk", nullable = false)
    private boolean atRisk;

    @Column(name = "ticket_sla_breached", nullable = false, updatable = false)
    private boolean breached;

    @Column(name = "ticket_sla_last_evaluated_at")
    private Instant lastEvaluatedAt;

    protected TicketSlaEntity() {
    }

    TicketSlaEntity(Long ticketId, Instant responseDueAt, Instant resolutionDueAt) {
        this.ticketId = ticketId;
        this.responseDueAt = responseDueAt;
        this.resolutionDueAt = resolutionDueAt;
    }

    void reschedule(Instant responseDueAt, Instant resolutionDueAt) {
        this.responseDueAt = responseDueAt;
        this.resolutionDueAt = resolutionDueAt;
        // Nuevos vencimientos: el riesgo se vuelve a evaluar desde cero (HU-14)
        this.atRisk = false;
        this.lastEvaluatedAt = null;
    }

    Long getTicketId() {
        return ticketId;
    }

    Instant getResolutionDueAt() {
        return resolutionDueAt;
    }

    boolean isAtRisk() {
        return atRisk;
    }

    void markEvaluated(Instant evaluatedAt, boolean clearRisk) {
        if (clearRisk) {
            this.atRisk = false;
        }
        this.lastEvaluatedAt = evaluatedAt;
    }
}
