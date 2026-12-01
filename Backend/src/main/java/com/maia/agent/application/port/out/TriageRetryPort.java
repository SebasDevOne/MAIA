package com.maia.agent.application.port.out;

import java.time.Instant;

/** Intentos fallidos del triage por indisponibilidad del servicio de IA (tabla ticket_triage_retry). */
public interface TriageRetryPort {

    /** Intentos fallidos registrados hasta ahora; 0 si nunca fallo. */
    int failedAttempts(Long ticketId);

    /** Guarda el intento fallido y cuando se puede volver a intentar. */
    void recordFailedAttempt(Long ticketId, int failedAttempts, Instant nextAttemptAt, String lastError,
                             Instant recordedAt);
}
