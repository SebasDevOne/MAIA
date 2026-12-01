package com.maia.agent.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.maia.agent.application.exception.UnknownAgentSettingException;
import com.maia.agent.domain.exception.InvalidAgentSettingException;
import com.maia.agent.domain.setting.AgentSettingKey;
import com.maia.agent.support.InMemoryAgentSettingsPort;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AgentSettingsServiceTest {

    private InMemoryAgentSettingsPort port;
    private AgentSettingsService service;

    @BeforeEach
    void setUp() {
        port = new InMemoryAgentSettingsPort();
        service = new AgentSettingsService(port, defaults("0.90"));
    }

    @Test
    void initializeDefaultsDoesNotOverwriteValuesAlreadyChangedByAnAdmin() {
        port.save("CONFIDENCE_THRESHOLD", "0.75", "x");

        service.initializeDefaults();

        assertThat(service.confidenceThreshold()).isEqualByComparingTo("0.75");
        assertThat(service.escalationCooldown()).isEqualTo(Duration.ofMinutes(10));
    }

    @Test
    void updateValidatesAndAppliesImmediately() {
        service.initializeDefaults();

        service.update("ESCALATION_SCAN_INTERVAL_MS", "30000");

        assertThat(service.escalationScanInterval()).isEqualTo(Duration.ofSeconds(30));
    }

    @Test
    void updateRejectsUnknownKeysAndInvalidValues() {
        assertThatThrownBy(() -> service.update("NO_EXISTE", "0.2"))
                .isInstanceOf(UnknownAgentSettingException.class);
        assertThatThrownBy(() -> service.update("CONFIDENCE_THRESHOLD", "7"))
                .isInstanceOf(InvalidAgentSettingException.class);
    }

    @Test
    void corruptValueInDatabaseFallsBackToInitialValue() {
        port.putRaw("CONFIDENCE_THRESHOLD", "no-numero");

        assertThat(service.confidenceThreshold()).isEqualByComparingTo(new BigDecimal("0.90"));
    }

    @Test
    void invalidInitialValueFailsFastAtStartup() {
        assertThatThrownBy(() -> new AgentSettingsService(port, defaults("1.5")))
                .isInstanceOf(InvalidAgentSettingException.class);
    }

    @Test
    void listReturnsEveryAgentKeyEvenBeforeInitialization() {
        assertThat(service.list()).extracting(e -> e.key())
                .containsExactly("CONFIDENCE_THRESHOLD", "ESCALATION_COOLDOWN_MINUTES",
                        "ESCALATION_SCAN_INTERVAL_MS", "TRIAGE_RECOVERY_AFTER_MINUTES",
                        "TRIAGE_MAX_ATTEMPTS", "SIMILARITY_MIN_SCORE", "SUGGESTIONS_MAX");
    }

    private static Map<AgentSettingKey, String> defaults(String threshold) {
        Map<AgentSettingKey, String> defaults = new EnumMap<>(AgentSettingKey.class);
        defaults.put(AgentSettingKey.CONFIDENCE_THRESHOLD, threshold);
        defaults.put(AgentSettingKey.ESCALATION_COOLDOWN_MINUTES, "10");
        defaults.put(AgentSettingKey.ESCALATION_SCAN_INTERVAL_MS, "60000");
        defaults.put(AgentSettingKey.TRIAGE_RECOVERY_AFTER_MINUTES, "5");
        defaults.put(AgentSettingKey.TRIAGE_MAX_ATTEMPTS, "4");
        defaults.put(AgentSettingKey.SIMILARITY_MIN_SCORE, "0.01");
        defaults.put(AgentSettingKey.SUGGESTIONS_MAX, "5");
        return defaults;
    }
}
