package com.maia.agent.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * HU-15 + HU-16: que hacer con un ticket en riesgo. Orden de evaluacion:
 * <ol>
 *   <li>Enfriamiento: si la asignacion vigente es muy reciente, no se toca (evita reasignar en bucle).</li>
 *   <li>Limite (HU-16): si ya se alcanzo max_auto_reassignments, se entrega a un humano.</li>
 *   <li>Si el tiempo consumido llega al umbral de escalamiento y el nivel es menor a 3, se escala.</li>
 *   <li>En otro caso, se reasigna a otro tecnico del mismo nivel.</li>
 * </ol>
 */
public final class EscalationPolicy {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private EscalationPolicy() {
    }

    public static EscalationAction decide(EscalationContext context) {
        if (context.isInCooldown()) {
            return EscalationAction.SKIP_COOLDOWN;
        }
        if (ReassignmentLimitPolicy.isReached(context.autoReassignmentCount(), context.maxAutoReassignments())) {
            return EscalationAction.HANDOFF_LIMIT_REACHED;
        }
        boolean thresholdReached = context.consumedPct().compareTo(BigDecimal.valueOf(context.escalationThresholdPct())) >= 0;
        if (thresholdReached && context.requiredSupportLevel() < AgentTicket.MAX_SUPPORT_LEVEL) {
            return EscalationAction.ESCALATE;
        }
        return EscalationAction.REASSIGN;
    }

    /** % del tiempo de resolucion consumido: (ahora - creado) / (vence - creado) x 100, con 2 decimales. */
    public static BigDecimal consumedPct(Instant createdAt, Instant resolutionDueAt, Instant now) {
        long total = Duration.between(createdAt, resolutionDueAt).toMillis();
        if (total <= 0) {
            return HUNDRED;
        }
        long elapsed = Math.max(0, Duration.between(createdAt, now).toMillis());
        return BigDecimal.valueOf(elapsed).multiply(HUNDRED).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }

    public enum EscalationAction {
        SKIP_COOLDOWN, HANDOFF_LIMIT_REACHED, ESCALATE, REASSIGN
    }

    /**
     * Datos de la decision. currentAssignmentStartedAt es nulo si el ticket no tiene asignacion vigente
     * (en ese caso no hay enfriamiento que respetar).
     */
    public record EscalationContext(Instant now, Instant createdAt, Instant resolutionDueAt, int escalationThresholdPct,
                                    int requiredSupportLevel, int autoReassignmentCount, int maxAutoReassignments,
                                    Instant currentAssignmentStartedAt, Duration cooldown) {

        public EscalationContext {
            Objects.requireNonNull(now, "now");
            Objects.requireNonNull(createdAt, "createdAt");
            Objects.requireNonNull(resolutionDueAt, "resolutionDueAt");
            Objects.requireNonNull(cooldown, "cooldown");
        }

        public BigDecimal consumedPct() {
            return EscalationPolicy.consumedPct(createdAt, resolutionDueAt, now);
        }

        boolean isInCooldown() {
            return currentAssignmentStartedAt != null && now.isBefore(currentAssignmentStartedAt.plus(cooldown));
        }
    }
}
