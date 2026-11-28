package com.maia.agent.application.service;

import com.maia.agent.application.exception.UnknownAgentSettingException;
import com.maia.agent.application.port.in.ManageAgentSettingsUseCase;
import com.maia.agent.application.port.in.ReadAgentSettingsUseCase;
import com.maia.agent.application.port.out.AgentSettingsPort;
import com.maia.agent.application.port.out.AgentSettingsPort.AgentSettingEntry;
import com.maia.agent.domain.exception.InvalidAgentSettingException;
import com.maia.agent.domain.setting.AgentSettingKey;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Configuracion del agente: el .env da el valor inicial, la base es la fuente de verdad y el endpoint la cambia.
 * Al guardarse en base, todas las instancias leen el mismo valor.
 */
public class AgentSettingsService implements ManageAgentSettingsUseCase, ReadAgentSettingsUseCase {

    private static final Logger log = LoggerFactory.getLogger(AgentSettingsService.class);

    private final AgentSettingsPort settingsPort;
    private final Map<AgentSettingKey, String> defaults;

    public AgentSettingsService(AgentSettingsPort settingsPort, Map<AgentSettingKey, String> defaults) {
        this.settingsPort = settingsPort;
        this.defaults = new EnumMap<>(AgentSettingKey.class);
        for (AgentSettingKey key : AgentSettingKey.values()) {
            String value = defaults.get(key);
            if (value == null) {
                throw new IllegalArgumentException("Falta el valor inicial de " + key);
            }
            // Falla al arrancar si el .env trae un valor invalido
            this.defaults.put(key, key.normalize(value));
        }
    }

    @Override
    public void initializeDefaults() {
        defaults.forEach((key, value) -> {
            if (settingsPort.insertIfAbsent(key.name(), value, key.description())) {
                log.info("Configuracion del agente inicializada: {}={}", key, value);
            }
        });
    }

    @Override
    public List<AgentSettingEntry> list() {
        return Arrays.stream(AgentSettingKey.values())
                .map(key -> settingsPort.find(key.name())
                        .orElseGet(() -> new AgentSettingEntry(key.name(), defaults.get(key), key.description(), null)))
                .toList();
    }

    @Override
    public AgentSettingEntry update(String key, String value) {
        AgentSettingKey settingKey = AgentSettingKey.fromKey(key)
                .orElseThrow(() -> new UnknownAgentSettingException(key));
        AgentSettingEntry saved = settingsPort.save(settingKey.name(), settingKey.normalize(value),
                settingKey.description());
        log.info("Configuracion del agente actualizada: {}={}", saved.key(), saved.value());
        return saved;
    }

    @Override
    public BigDecimal confidenceThreshold() {
        return new BigDecimal(current(AgentSettingKey.CONFIDENCE_THRESHOLD));
    }

    @Override
    public Duration escalationCooldown() {
        return Duration.ofMinutes(Long.parseLong(current(AgentSettingKey.ESCALATION_COOLDOWN_MINUTES)));
    }

    @Override
    public Duration escalationScanInterval() {
        return Duration.ofMillis(Long.parseLong(current(AgentSettingKey.ESCALATION_SCAN_INTERVAL_MS)));
    }

    @Override
    public Duration triageRecoveryAge() {
        return Duration.ofMinutes(Long.parseLong(current(AgentSettingKey.TRIAGE_RECOVERY_AFTER_MINUTES)));
    }

    @Override
    public int triageMaxAttempts() {
        return Integer.parseInt(current(AgentSettingKey.TRIAGE_MAX_ATTEMPTS));
    }

    @Override
    public BigDecimal suggestionMinScore() {
        return new BigDecimal(current(AgentSettingKey.SIMILARITY_MIN_SCORE));
    }

    @Override
    public int suggestionsMax() {
        return Integer.parseInt(current(AgentSettingKey.SUGGESTIONS_MAX));
    }

    /** Valor vigente en base; si falta o alguien lo dejo invalido a mano, usa el del .env y avisa. */
    private String current(AgentSettingKey key) {
        try {
            return settingsPort.find(key.name())
                    .map(entry -> key.normalize(entry.value()))
                    .orElseGet(() -> defaults.get(key));
        } catch (InvalidAgentSettingException ex) {
            log.warn("Valor invalido en agent_setting para {} ({}); se usa el valor inicial", key, ex.getMessage());
            return defaults.get(key);
        }
    }
}
