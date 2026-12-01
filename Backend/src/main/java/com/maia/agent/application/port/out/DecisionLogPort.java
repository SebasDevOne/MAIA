package com.maia.agent.application.port.out;

import com.maia.agent.domain.model.DecisionType;
import com.maia.agent.domain.model.ReviewStatus;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Bitacora de decisiones del agente (agent_decision). Devuelve el id para enlazar historial y asignaciones. */
public interface DecisionLogPort {

    Long record(AgentDecisionRecord decision);

    record AgentDecisionRecord(Long ticketId, DecisionType type, String justification, BigDecimal confidence,
                               ReviewStatus reviewStatus, Map<String, Object> payload) {

        public AgentDecisionRecord {
            Objects.requireNonNull(ticketId, "ticketId");
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(confidence, "confidence");
            Objects.requireNonNull(reviewStatus, "reviewStatus");
            if (justification == null || justification.isBlank()) {
                throw new IllegalArgumentException("Toda decision necesita justificacion");
            }
            if (confidence.signum() < 0 || confidence.compareTo(BigDecimal.ONE) > 0) {
                throw new IllegalArgumentException("La confianza debe estar entre 0 y 1");
            }
            // El agente solo crea decisiones; confirmarlas o corregirlas es trabajo humano
            if (reviewStatus != ReviewStatus.NOT_REQUIRED && reviewStatus != ReviewStatus.PENDING) {
                throw new IllegalArgumentException("El agente no puede registrar una decision ya revisada");
            }
            // Copia inmodificable que admite valores nulos (p. ej. cliente sin tipo) y conserva el orden
            payload = payload == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(payload));
        }
    }
}
