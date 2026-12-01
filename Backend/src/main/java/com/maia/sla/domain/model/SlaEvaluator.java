package com.maia.sla.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;

/**
 * HU-14: reglas puras para decidir si un ticket esta "en riesgo" o ya incumplio su SLA.
 * <ul>
 *   <li>En riesgo: el % del tiempo de resolucion consumido, (ahora - creado) / (vence - creado), llego al umbral
 *       de alerta de la politica de su prioridad (p. ej. 70 %). La marca solo se enciende aqui; la apaga el
 *       agente cuando actua (HU-15) o el recalculo de vencimientos.</li>
 *   <li>Incumplido: ya paso el vencimiento de resolucion, o paso el de respuesta sin primera respuesta, o la
 *       primera respuesta llego despues del vencimiento. Se recalcula siempre, asi que si la prioridad cambia y
 *       los vencimientos se mueven, deja de estar incumplido cuando corresponde.</li>
 * </ul>
 */
public final class SlaEvaluator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private SlaEvaluator() {
    }

    public static SlaVerdict evaluate(SlaSnapshot sla, int alertThresholdPct, Instant now) {
        BigDecimal consumed = consumedPct(sla.createdAt(), sla.resolutionDueAt(), now);
        boolean reachedThreshold = consumed.compareTo(BigDecimal.valueOf(alertThresholdPct)) >= 0;
        boolean breached = isBreached(sla, now);
        return new SlaVerdict(sla.atRisk() || reachedThreshold, breached, sla.firstResponseAt(), consumed);
    }

    static boolean isBreached(SlaSnapshot sla, Instant now) {
        if (now.isAfter(sla.resolutionDueAt())) {
            return true;
        }
        if (sla.firstResponseAt() == null) {
            return now.isAfter(sla.responseDueAt());
        }
        return sla.firstResponseAt().isAfter(sla.responseDueAt());
    }

    /** % del tiempo de resolucion consumido, con 2 decimales. Un plazo vacio o negativo cuenta como consumido. */
    public static BigDecimal consumedPct(Instant createdAt, Instant resolutionDueAt, Instant now) {
        long total = Duration.between(createdAt, resolutionDueAt).toMillis();
        if (total <= 0) {
            return HUNDRED;
        }
        long elapsed = Math.max(0, Duration.between(createdAt, now).toMillis());
        return BigDecimal.valueOf(elapsed).multiply(HUNDRED)
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }
}
