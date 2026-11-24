package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.TriageRetryPort;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * ticket_triage_retry con SQL nativo. El upsert hace que dos trabajadores que fallen a la vez sobre el mismo
 * ticket no choquen por la llave primaria: gana el ultimo y, como mucho, se cuenta un intento de menos.
 */
@Component
class JpaTriageRetryAdapter implements TriageRetryPort {

    static final int MAX_ERROR_LENGTH = 500;

    private static final String FIND_ATTEMPTS =
            "SELECT attempts FROM ticket_triage_retry WHERE ticket_id = :ticketId";

    private static final String UPSERT = """
            INSERT INTO ticket_triage_retry (ticket_id, attempts, next_attempt_at, last_error, updated_at)
            VALUES (:ticketId, :attempts, :nextAttemptAt, :lastError, :recordedAt)
            ON CONFLICT (ticket_id) DO UPDATE SET
                attempts = EXCLUDED.attempts,
                next_attempt_at = EXCLUDED.next_attempt_at,
                last_error = EXCLUDED.last_error,
                updated_at = EXCLUDED.updated_at
            """;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public int failedAttempts(Long ticketId) {
        List<?> rows = entityManager.createNativeQuery(FIND_ATTEMPTS)
                .setParameter("ticketId", ticketId)
                .getResultList();
        return rows.isEmpty() ? 0 : ((Number) rows.getFirst()).intValue();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordFailedAttempt(Long ticketId, int failedAttempts, Instant nextAttemptAt, String lastError,
                                    Instant recordedAt) {
        entityManager.createNativeQuery(UPSERT)
                .setParameter("ticketId", ticketId)
                .setParameter("attempts", (short) failedAttempts)
                .setParameter("nextAttemptAt", nextAttemptAt)
                .setParameter("lastError", truncate(lastError))
                .setParameter("recordedAt", recordedAt)
                .executeUpdate();
    }

    private static String truncate(String error) {
        String value = error == null || error.isBlank() ? "sin detalle" : error;
        return value.length() <= MAX_ERROR_LENGTH ? value : value.substring(0, MAX_ERROR_LENGTH);
    }
}
