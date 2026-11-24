package com.maia.agent.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.maia.agent.domain.model.EscalationPolicy.EscalationAction;
import com.maia.agent.domain.model.EscalationPolicy.EscalationContext;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class EscalationPolicyTest {

    private static final Instant CREATED = Instant.parse("2026-11-22T08:00:00Z");
    private static final Instant DUE = CREATED.plus(Duration.ofMinutes(480));   // HIGH
    private static final Duration COOLDOWN = Duration.ofMinutes(10);

    @Test
    void consumedPercentageIsElapsedOverResolutionWindow() {
        assertThat(EscalationPolicy.consumedPct(CREATED, DUE, CREATED.plus(Duration.ofMinutes(240))))
                .isEqualByComparingTo("50.00");
        assertThat(EscalationPolicy.consumedPct(CREATED, DUE, CREATED.plus(Duration.ofMinutes(600))))
                .isEqualByComparingTo("125.00");
        assertThat(EscalationPolicy.consumedPct(CREATED, CREATED, CREATED)).isEqualByComparingTo("100");
    }

    @Test
    void belowThresholdReassigns() {
        assertThat(decide(minutes(100), 1, 0, minutes(30))).isEqualTo(EscalationAction.REASSIGN);
    }

    @Test
    void reachingThresholdEscalatesWhileLevelIsBelowThree() {
        // 432 / 480 = 90 %
        assertThat(decide(minutes(432), 1, 0, minutes(30))).isEqualTo(EscalationAction.ESCALATE);
        assertThat(decide(minutes(431), 2, 0, minutes(30))).isEqualTo(EscalationAction.REASSIGN);
    }

    @Test
    void atMaximumLevelItReassignsInsteadOfEscalating() {
        assertThat(decide(minutes(470), 3, 0, minutes(30))).isEqualTo(EscalationAction.REASSIGN);
    }

    @Test
    void limitReachedHandsOffEvenIfEscalationWouldApply() {
        assertThat(decide(minutes(470), 1, 2, minutes(30))).isEqualTo(EscalationAction.HANDOFF_LIMIT_REACHED);
    }

    @Test
    void recentAssignmentIsLeftAloneDuringCooldown() {
        Instant now = minutes(100);
        assertThat(decide(now, 1, 0, now.minus(Duration.ofMinutes(9)))).isEqualTo(EscalationAction.SKIP_COOLDOWN);
        assertThat(decide(now, 1, 0, now.minus(Duration.ofMinutes(10)))).isEqualTo(EscalationAction.REASSIGN);
    }

    @Test
    void cooldownIsCheckedBeforeTheLimit() {
        Instant now = minutes(100);
        assertThat(decide(now, 1, 5, now.minus(Duration.ofMinutes(1)))).isEqualTo(EscalationAction.SKIP_COOLDOWN);
    }

    @Test
    void ticketWithoutCurrentAssignmentHasNoCooldown() {
        assertThat(decide(minutes(100), 1, 0, null)).isEqualTo(EscalationAction.REASSIGN);
    }

    private static EscalationAction decide(Instant now, int level, int reassignments, Instant assignedAt) {
        return EscalationPolicy.decide(new EscalationContext(now, CREATED, DUE, 90, level, reassignments, 2,
                assignedAt, COOLDOWN));
    }

    private static Instant minutes(long minutes) {
        return CREATED.plus(Duration.ofMinutes(minutes));
    }
}
