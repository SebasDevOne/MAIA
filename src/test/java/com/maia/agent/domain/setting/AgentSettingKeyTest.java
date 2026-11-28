package com.maia.agent.domain.setting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.maia.agent.domain.exception.InvalidAgentSettingException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AgentSettingKeyTest {

    @Test
    void confidenceThresholdAcceptsDecimalsWithinZeroAndOne() {
        assertThat(AgentSettingKey.CONFIDENCE_THRESHOLD.normalize(" 0.85 ")).isEqualTo("0.85");
        assertThat(AgentSettingKey.CONFIDENCE_THRESHOLD.normalize("0")).isEqualTo("0");
        assertThat(AgentSettingKey.CONFIDENCE_THRESHOLD.normalize("1")).isEqualTo("1");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.01", "-0.1", "abc", "", " "})
    void confidenceThresholdRejectsInvalidValues(String value) {
        assertThatThrownBy(() -> AgentSettingKey.CONFIDENCE_THRESHOLD.normalize(value))
                .isInstanceOf(InvalidAgentSettingException.class);
    }

    @Test
    void integerKeysRejectFractionsAndNormalizeTrailingZeros() {
        assertThat(AgentSettingKey.ESCALATION_COOLDOWN_MINUTES.normalize("15.0")).isEqualTo("15");
        assertThatThrownBy(() -> AgentSettingKey.ESCALATION_COOLDOWN_MINUTES.normalize("1.5"))
                .isInstanceOf(InvalidAgentSettingException.class);
    }

    @Test
    void scanIntervalHasAFloorToProtectTheDatabase() {
        assertThatThrownBy(() -> AgentSettingKey.ESCALATION_SCAN_INTERVAL_MS.normalize("100"))
                .isInstanceOf(InvalidAgentSettingException.class);
        assertThat(AgentSettingKey.ESCALATION_SCAN_INTERVAL_MS.normalize("5000")).isEqualTo("5000");
    }

    @Test
    void unknownKeyIsNotResolved() {
        assertThat(AgentSettingKey.fromKey("SIMILARITY_MIN_SCORE")).isEmpty();
        assertThat(AgentSettingKey.fromKey("CONFIDENCE_THRESHOLD")).contains(AgentSettingKey.CONFIDENCE_THRESHOLD);
    }
}
