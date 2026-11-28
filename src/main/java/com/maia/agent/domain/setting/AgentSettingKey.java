package com.maia.agent.domain.setting;

import com.maia.agent.domain.exception.InvalidAgentSettingException;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Optional;

/**
 * Parametros configurables del agente (tabla agent_setting). Cada clave sabe validar su propio valor,
 * asi la regla vive en un solo lugar y sirve igual para el .env y para el endpoint.
 */
public enum AgentSettingKey {

    CONFIDENCE_THRESHOLD("Confianza minima para que el agente actue solo (HU-11)",
            false, BigDecimal.ZERO, BigDecimal.ONE),
    ESCALATION_COOLDOWN_MINUTES("Minutos minimos de la asignacion vigente antes de reasignar (HU-15)",
            true, BigDecimal.ZERO, BigDecimal.valueOf(1_440)),
    ESCALATION_SCAN_INTERVAL_MS("Milisegundos entre barridos de tickets en riesgo (HU-15)",
            true, BigDecimal.valueOf(5_000), BigDecimal.valueOf(86_400_000)),
    TRIAGE_RECOVERY_AFTER_MINUTES("Minutos en NEW tras los cuales el agente reintenta el triage; tambien es la "
            + "espera base entre reintentos cuando el servicio de IA no responde",
            true, BigDecimal.ONE, BigDecimal.valueOf(1_440)),
    TRIAGE_MAX_ATTEMPTS("Intentos con el servicio de IA caido antes de pasar el ticket a revision humana",
            true, BigDecimal.ONE, BigDecimal.TEN),
    SIMILARITY_MIN_SCORE("Puntaje minimo de similitud para sugerir una solucion (HU-13)",
            false, BigDecimal.ZERO, BigDecimal.ONE),
    SUGGESTIONS_MAX("Maximo de sugerencias por ticket (HU-13)",
            true, BigDecimal.ONE, BigDecimal.valueOf(20));

    private final String description;
    private final boolean integer;
    private final BigDecimal min;
    private final BigDecimal max;

    AgentSettingKey(String description, boolean integer, BigDecimal min, BigDecimal max) {
        this.description = description;
        this.integer = integer;
        this.min = min;
        this.max = max;
    }

    public String description() {
        return description;
    }

    public static Optional<AgentSettingKey> fromKey(String key) {
        return Arrays.stream(values()).filter(k -> k.name().equals(key)).findFirst();
    }

    /** Valida y normaliza el valor; lanza InvalidAgentSettingException si no es aceptable. */
    public String normalize(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            throw new InvalidAgentSettingException(name() + " no puede estar vacio");
        }
        BigDecimal value;
        try {
            value = new BigDecimal(rawValue.trim());
        } catch (NumberFormatException ex) {
            throw new InvalidAgentSettingException(name() + " debe ser numerico");
        }
        if (integer && value.stripTrailingZeros().scale() > 0) {
            throw new InvalidAgentSettingException(name() + " debe ser un numero entero");
        }
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new InvalidAgentSettingException(
                    name() + " debe estar entre " + min.toPlainString() + " y " + max.toPlainString());
        }
        return integer ? value.toBigIntegerExact().toString() : value.toPlainString();
    }
}
