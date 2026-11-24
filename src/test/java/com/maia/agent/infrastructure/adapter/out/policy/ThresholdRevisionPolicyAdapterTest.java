package com.maia.agent.infrastructure.adapter.out.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.maia.agent.application.port.in.ReadAgentSettingsUseCase;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ThresholdRevisionPolicyAdapterTest {

    private final ReadAgentSettingsUseCase settings = mock(ReadAgentSettingsUseCase.class);
    private final ThresholdRevisionPolicyAdapter policy = new ThresholdRevisionPolicyAdapter(settings);

    @Test
    void confidenceBelowThresholdNeedsReviewAndEqualOrAboveDoesNot() {
        given(settings.confidenceThreshold()).willReturn(new BigDecimal("0.90"));

        assertThat(policy.needsReview(new BigDecimal("0.899"))).isTrue();
        assertThat(policy.needsReview(new BigDecimal("0.900"))).isFalse();
        assertThat(policy.needsReview(new BigDecimal("0.95"))).isFalse();
        assertThat(policy.needsReview(null)).isTrue();
    }

    @Test
    void thresholdChangeAppliesOnNextEvaluation() {
        given(settings.confidenceThreshold()).willReturn(new BigDecimal("0.90"), new BigDecimal("0.50"));

        assertThat(policy.needsReview(new BigDecimal("0.60"))).isTrue();
        assertThat(policy.needsReview(new BigDecimal("0.60"))).isFalse();
    }
}
