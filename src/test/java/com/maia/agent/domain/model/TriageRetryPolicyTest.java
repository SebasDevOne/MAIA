package com.maia.agent.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class TriageRetryPolicyTest {

    private static final Instant NOW = Instant.parse("2026-11-22T10:00:00Z");
    private static final Duration BASE = Duration.ofMinutes(5);

    @Test
    void waitDoublesOnEveryFailedAttempt() {
        assertThat(TriageRetryPolicy.nextAttemptAt(NOW, BASE, 1)).isEqualTo(NOW.plus(Duration.ofMinutes(5)));
        assertThat(TriageRetryPolicy.nextAttemptAt(NOW, BASE, 2)).isEqualTo(NOW.plus(Duration.ofMinutes(10)));
        assertThat(TriageRetryPolicy.nextAttemptAt(NOW, BASE, 3)).isEqualTo(NOW.plus(Duration.ofMinutes(20)));
    }

    @Test
    void waitIsCappedSoItNeverGrowsWithoutLimit() {
        Instant capped = NOW.plus(BASE.multipliedBy(64));
        assertThat(TriageRetryPolicy.nextAttemptAt(NOW, BASE, 7)).isEqualTo(capped);
        assertThat(TriageRetryPolicy.nextAttemptAt(NOW, BASE, 50)).isEqualTo(capped);
    }

    @Test
    void exhaustedWhenFailedAttemptsReachTheMaximum() {
        assertThat(TriageRetryPolicy.isExhausted(3, 4)).isFalse();
        assertThat(TriageRetryPolicy.isExhausted(4, 4)).isTrue();
        assertThat(TriageRetryPolicy.isExhausted(1, 1)).isTrue();
    }

    @Test
    void rejectsInvalidArguments() {
        assertThatThrownBy(() -> TriageRetryPolicy.nextAttemptAt(NOW, BASE, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TriageRetryPolicy.isExhausted(1, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
