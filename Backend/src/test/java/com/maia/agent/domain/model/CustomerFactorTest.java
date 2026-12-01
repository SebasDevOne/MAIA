package com.maia.agent.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CustomerFactorTest {

    @Test
    void customerWithoutTypeGetsNeutralFactor() {
        CustomerFactor factor = CustomerFactor.of(null, null);

        assertThat(factor.value()).isEqualByComparingTo("1.00");
        assertThat(factor.comesFromCustomerType()).isFalse();
        assertThat(factor.describe()).contains("1.00").contains("sin tipo");
    }

    @Test
    void customerTypeFactorIsAppliedAndDescribed() {
        CustomerFactor factor = CustomerFactor.of("PREMIUM", new BigDecimal("1.25"));

        assertThat(factor.value()).isEqualByComparingTo("1.25");
        assertThat(factor.describe()).isEqualTo("Factor de tipo de cliente aplicado: 1.25 (PREMIUM)");
    }

    @Test
    void factorIsNormalizedToTwoDecimals() {
        assertThat(CustomerFactor.of("X", new BigDecimal("1.5")).value().toPlainString()).isEqualTo("1.50");
    }

    @Test
    void nonPositiveFactorIsRejected() {
        assertThatThrownBy(() -> CustomerFactor.of("X", BigDecimal.ZERO)).isInstanceOf(IllegalArgumentException.class);
    }
}
