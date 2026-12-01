package com.maia.agent.infrastructure.config;

import com.maia.agent.domain.setting.AgentSettingKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Configuracion del agente leida del .env / application.yml.
 * Los valores marcados como "en caliente" son solo el valor inicial: luego mandan agent_setting y el endpoint.
 */
@Validated
@ConfigurationProperties("maia.agent")
public record AgentProperties(
        @NotNull @DefaultValue("0.90") BigDecimal confidenceThreshold,
        @DefaultValue("true") boolean schedulingEnabled,
        @Valid @NotNull @DefaultValue Escalation escalation,
        @Valid @NotNull @DefaultValue Triage triage,
        @Valid @NotNull @DefaultValue Suggestions suggestions,
        @Valid @NotNull @DefaultValue Executor executor,
        @Valid @NotNull @DefaultValue Llm llm) {

    public record Escalation(
            @DefaultValue("60000") long scanIntervalMs,
            @DefaultValue("10") int cooldownMinutes,
            @Min(1) @Max(1000) @DefaultValue("100") int batchSize) {
    }

    public record Triage(
            @DefaultValue("5") int recoveryAfterMinutes,
            @DefaultValue("4") int maxAttempts,
            @NotBlank @DefaultValue("MEDIUM") String provisionalPriority,
            @Min(5000) @DefaultValue("120000") long recoveryIntervalMs,
            @Min(1) @Max(1000) @DefaultValue("50") int recoveryBatchSize) {
    }

    public record Suggestions(
            @NotNull @DefaultValue("0.01") BigDecimal minScore,
            @Min(1) @Max(20) @DefaultValue("5") int max) {
    }

    public record Executor(
            @Min(1) @DefaultValue("4") int corePoolSize,
            @Min(1) @DefaultValue("8") int maxPoolSize,
            @Min(0) @DefaultValue("500") int queueCapacity) {
    }

    public record Llm(
            String baseUrl,
            String apiKey,
            @Min(100) @DefaultValue("3000") long connectTimeoutMs,
            @Min(100) @DefaultValue("20000") long readTimeoutMs,
            @Valid @NotNull @DefaultValue CircuitBreaker circuitBreaker,
            @Valid @NotNull @DefaultValue Stub stub) {

        public boolean isRemoteConfigured() {
            return baseUrl != null && !baseUrl.isBlank();
        }
    }

    /** Circuit breaker del cliente REST: se abre si falla el porcentaje dado de las ultimas llamadas. */
    public record CircuitBreaker(
            @Min(1) @Max(100) @DefaultValue("50") int failureRateThreshold,
            @Min(1) @DefaultValue("10") int slidingWindowSize,
            @Min(1) @DefaultValue("5") int minimumNumberOfCalls,
            @Min(1) @DefaultValue("30") int openStateSeconds) {
    }

    public record Stub(
            Long categoryId,
            @Min(1) @Max(5) @DefaultValue("3") int urgency,
            @Min(1) @Max(5) @DefaultValue("3") int impact,
            @NotNull @DefaultValue("0.95") BigDecimal confidence,
            @DefaultValue("Clasificacion fija del stub: no hay servicio de IA configurado") String justification) {
    }

    /** Valores iniciales de las claves configurables en caliente. */
    public Map<AgentSettingKey, String> settingDefaults() {
        Map<AgentSettingKey, String> defaults = new EnumMap<>(AgentSettingKey.class);
        defaults.put(AgentSettingKey.CONFIDENCE_THRESHOLD, confidenceThreshold.toPlainString());
        defaults.put(AgentSettingKey.ESCALATION_COOLDOWN_MINUTES, String.valueOf(escalation.cooldownMinutes()));
        defaults.put(AgentSettingKey.ESCALATION_SCAN_INTERVAL_MS, String.valueOf(escalation.scanIntervalMs()));
        defaults.put(AgentSettingKey.TRIAGE_RECOVERY_AFTER_MINUTES, String.valueOf(triage.recoveryAfterMinutes()));
        defaults.put(AgentSettingKey.TRIAGE_MAX_ATTEMPTS, String.valueOf(triage.maxAttempts()));
        defaults.put(AgentSettingKey.SIMILARITY_MIN_SCORE, suggestions.minScore().toPlainString());
        defaults.put(AgentSettingKey.SUGGESTIONS_MAX, String.valueOf(suggestions.max()));
        return defaults;
    }
}
