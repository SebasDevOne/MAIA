package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/** Intentos fallidos del triage. Se lee por JPA y se escribe con el upsert del repositorio. */
@Entity
@Immutable
@Table(name = "ticket_triage_retry")
class TicketTriageRetryEntity {

    @Id
    @Column(name = "ticket_id")
    private Long ticketId;

    @Column(name = "attempts")
    private Short attempts;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "updated_at")
    private Instant updatedAt;

    protected TicketTriageRetryEntity() {
    }
}
