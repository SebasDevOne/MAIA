package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.TriageRetryPort;
import java.time.Instant;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class JpaTriageRetryAdapter implements TriageRetryPort {

    static final int MAX_ERROR_LENGTH = 500;

    private final TicketTriageRetryJpaRepository repository;

    JpaTriageRetryAdapter(TicketTriageRetryJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public int failedAttempts(Long ticketId) {
        return repository.findAttempts(ticketId).map(Short::intValue).orElse(0);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordFailedAttempt(Long ticketId, int failedAttempts, Instant nextAttemptAt, String lastError,
                                    Instant recordedAt) {
        repository.upsert(ticketId, (short) failedAttempts, nextAttemptAt, truncate(lastError), recordedAt);
    }

    private static String truncate(String error) {
        String value = error == null || error.isBlank() ? "sin detalle" : error;
        return value.length() <= MAX_ERROR_LENGTH ? value : value.substring(0, MAX_ERROR_LENGTH);
    }
}
