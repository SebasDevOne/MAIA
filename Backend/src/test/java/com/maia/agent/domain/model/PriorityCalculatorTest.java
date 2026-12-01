package com.maia.agent.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PriorityCalculatorTest {

    // Mismo catalogo que la semilla V2
    private static final List<PriorityRange> RANGES = List.of(
            range(1L, "LOW", 1, "0.00", "6.00"),
            range(2L, "MEDIUM", 2, "6.00", "12.00"),
            range(3L, "HIGH", 3, "12.00", "20.00"),
            range(4L, "CRITICAL", 4, "20.00", "38.00"));

    @Test
    void scoreIsUrgencyTimesImpactTimesFactor() {
        assertThat(PriorityCalculator.score(4, 3, CustomerFactor.of("PREMIUM", new BigDecimal("1.25"))))
                .isEqualByComparingTo("15.00");
        assertThat(PriorityCalculator.score(5, 5, CustomerFactor.of("CRITICAL", new BigDecimal("1.50"))))
                .isEqualByComparingTo("37.50");
    }

    @Test
    void customerWithoutTypeUsesNeutralFactor() {
        BigDecimal score = PriorityCalculator.score(3, 2, CustomerFactor.of(null, null));

        assertThat(score).isEqualByComparingTo("6.00");
        assertThat(score.scale()).isEqualTo(2);
    }

    @ParameterizedTest(name = "puntaje {0} -> {1}")
    @CsvSource({
            "0.00, LOW",
            "5.99, LOW",
            "6.00, MEDIUM",      // borde inferior incluido
            "11.99, MEDIUM",
            "12.00, HIGH",
            "19.99, HIGH",
            "20.00, CRITICAL",
            "37.50, CRITICAL"    // maximo posible: 5 x 5 x 1.50
    })
    void resolvesHalfOpenRanges(String score, String expected) {
        assertThat(PriorityCalculator.resolve(new BigDecimal(score), RANGES).name()).isEqualTo(expected);
    }

    @Test
    void scoreAboveLastRangeFallsBackToHighestPriority() {
        assertThat(PriorityCalculator.resolve(new BigDecimal("38.00"), RANGES).name()).isEqualTo("CRITICAL");
    }

    @Test
    void gapInCatalogIsReported() {
        List<PriorityRange> withGap = List.of(range(1L, "LOW", 1, "0.00", "6.00"),
                range(3L, "HIGH", 3, "12.00", "38.00"));

        assertThatThrownBy(() -> PriorityCalculator.resolve(new BigDecimal("8.00"), withGap))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void urgencyAndImpactMustBeInScale() {
        CustomerFactor neutral = CustomerFactor.neutral();
        assertThatThrownBy(() -> PriorityCalculator.score(0, 3, neutral)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PriorityCalculator.score(3, 6, neutral)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void slaDeadlinesCountFromTicketCreation() {
        java.time.Instant created = java.time.Instant.parse("2026-11-22T10:00:00Z");
        SlaDeadlines deadlines = SlaDeadlines.from(created, new SlaPolicy(3L, 60, 480, 90, 2));

        assertThat(deadlines.responseDueAt()).isEqualTo("2026-11-22T11:00:00Z");
        assertThat(deadlines.resolutionDueAt()).isEqualTo("2026-11-22T18:00:00Z");
    }

    private static PriorityRange range(Long id, String name, int level, String min, String max) {
        return new PriorityRange(id, name, level, new BigDecimal(min), new BigDecimal(max));
    }
}
