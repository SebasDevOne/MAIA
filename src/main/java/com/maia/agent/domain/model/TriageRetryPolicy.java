package com.maia.agent.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Reintentos del triage cuando el servicio de IA no responde. La espera se duplica en cada intento
 * (base, 2 x base, 4 x base...) con un tope, para no insistir sobre un servicio caido.
 */
public final class TriageRetryPolicy {

    /** Tope del multiplicador: con base de 5 minutos, la espera maxima es de 5 h 20 min. */
    static final int MAX_BACKOFF_EXPONENT = 6;

    private TriageRetryPolicy() {
    }

    /** true cuando ya no quedan intentos y el ticket debe pasar a revision humana. */
    public static boolean isExhausted(int failedAttempts, int maxAttempts) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts debe ser al menos 1");
        }
        return failedAttempts >= maxAttempts;
    }

    /** Momento del siguiente intento despues de {@code failedAttempts} fallas seguidas (1 o mas). */
    public static Instant nextAttemptAt(Instant now, Duration baseDelay, int failedAttempts) {
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(baseDelay, "baseDelay");
        if (failedAttempts < 1) {
            throw new IllegalArgumentException("failedAttempts debe ser al menos 1");
        }
        int exponent = Math.min(failedAttempts - 1, MAX_BACKOFF_EXPONENT);
        return now.plus(baseDelay.multipliedBy(1L << exponent));
    }
}
