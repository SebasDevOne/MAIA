package com.maia.agent.infrastructure.adapter.out.persistence;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface TicketTriageRetryJpaRepository extends JpaRepository<TicketTriageRetryEntity, Long> {

    @Query("SELECT r.attempts FROM TicketTriageRetryEntity r WHERE r.ticketId = :ticketId")
    Optional<Short> findAttempts(@Param("ticketId") Long ticketId);

    /** SQL nativo: JPQL no tiene ON CONFLICT, y sin el dos fallos simultaneos chocarian por la llave primaria. */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            INSERT INTO ticket_triage_retry (ticket_id, ticket_triage_retry_attempts, ticket_triage_retry_next_attempt_at, ticket_triage_retry_last_error, ticket_triage_retry_updated_at)
            VALUES (:ticketId, :attempts, :nextAttemptAt, :lastError, :recordedAt)
            ON CONFLICT (ticket_id) DO UPDATE SET
                ticket_triage_retry_attempts = EXCLUDED.ticket_triage_retry_attempts,
                ticket_triage_retry_next_attempt_at = EXCLUDED.ticket_triage_retry_next_attempt_at,
                ticket_triage_retry_last_error = EXCLUDED.ticket_triage_retry_last_error,
                ticket_triage_retry_updated_at = EXCLUDED.ticket_triage_retry_updated_at
            """, nativeQuery = true)
    void upsert(@Param("ticketId") Long ticketId, @Param("attempts") short attempts,
                @Param("nextAttemptAt") Instant nextAttemptAt, @Param("lastError") String lastError,
                @Param("recordedAt") Instant recordedAt);
}
