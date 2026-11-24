package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Fila de historial escrita por el agente: changed_by siempre nulo y decision_id siempre presente. */
@Entity
@Table(name = "ticket_status_history")
class TicketStatusHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_id", nullable = false, updatable = false)
    private Long ticketId;

    @Column(name = "old_status_id", updatable = false)
    private Long oldStatusId;

    @Column(name = "new_status_id", nullable = false, updatable = false)
    private Long newStatusId;

    @Column(name = "decision_id", nullable = false, updatable = false)
    private Long decisionId;

    @Column(name = "reason", length = 250, updatable = false)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TicketStatusHistoryEntity() {
    }

    TicketStatusHistoryEntity(Long ticketId, Long oldStatusId, Long newStatusId, Long decisionId, String reason,
                              Instant createdAt) {
        this.ticketId = ticketId;
        this.oldStatusId = oldStatusId;
        this.newStatusId = newStatusId;
        this.decisionId = decisionId;
        this.reason = reason;
        this.createdAt = createdAt;
    }
}
