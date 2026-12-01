package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Fila de historial. Tiene un solo autor: changed_by (persona) o decision_id (agente). */
@Entity
@Table(name = "ticket_status_history")
class TicketStatusHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ticket_status_history_id")
    private Long id;

    @Column(name = "ticket_id", nullable = false, updatable = false)
    private Long ticketId;

    @Column(name = "old_status_id", updatable = false)
    private Long oldStatusId;

    @Column(name = "new_status_id", nullable = false, updatable = false)
    private Long newStatusId;

    @Column(name = "changed_by", updatable = false)
    private Long changedBy;

    @Column(name = "decision_id", updatable = false)
    private Long decisionId;

    @Column(name = "ticket_status_history_reason", length = 250, updatable = false)
    private String reason;

    @Column(name = "ticket_status_history_created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TicketStatusHistoryEntity() {
    }

    private TicketStatusHistoryEntity(Long ticketId, Long oldStatusId, Long newStatusId, Long changedBy,
                                      Long decisionId, String reason, Instant createdAt) {
        this.ticketId = ticketId;
        this.oldStatusId = oldStatusId;
        this.newStatusId = newStatusId;
        this.changedBy = changedBy;
        this.decisionId = decisionId;
        this.reason = reason;
        this.createdAt = createdAt;
    }

    static TicketStatusHistoryEntity byAgent(Long ticketId, Long oldStatusId, Long newStatusId, Long decisionId,
                                             String reason, Instant createdAt) {
        return new TicketStatusHistoryEntity(ticketId, oldStatusId, newStatusId, null, decisionId, reason, createdAt);
    }

    static TicketStatusHistoryEntity byUser(Long ticketId, Long oldStatusId, Long newStatusId, Long userId,
                                            String reason, Instant createdAt) {
        return new TicketStatusHistoryEntity(ticketId, oldStatusId, newStatusId, userId, null, reason, createdAt);
    }
}
