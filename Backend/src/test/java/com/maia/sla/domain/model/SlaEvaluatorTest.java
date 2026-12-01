package com.maia.sla.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class SlaEvaluatorTest {

    private static final Instant CREATED = Instant.parse("2026-11-01T10:00:00Z");
    // Resolucion en 10 horas: facil de razonar en porcentajes
    private static final Instant RESPONSE_DUE = CREATED.plus(Duration.ofHours(1));
    private static final Instant RESOLUTION_DUE = CREATED.plus(Duration.ofHours(10));

    private static SlaSnapshot sla(Instant firstResponseAt, boolean atRisk) {
        return new SlaSnapshot(1L, CREATED, RESPONSE_DUE, RESOLUTION_DUE, firstResponseAt, firstResponseAt != null,
                atRisk, false, 70);
    }

    @Test
    void belowTheAlertThresholdIsNotAtRisk() {
        SlaVerdict verdict = SlaEvaluator.evaluate(sla(CREATED.plusSeconds(60), false), 70,
                CREATED.plus(Duration.ofHours(6)));

        assertThat(verdict.atRisk()).isFalse();
        assertThat(verdict.consumedPct()).isEqualByComparingTo(new BigDecimal("60.00"));
    }

    @Test
    void exactlyAtTheThresholdIsAtRisk() {
        SlaVerdict verdict = SlaEvaluator.evaluate(sla(CREATED.plusSeconds(60), false), 70,
                CREATED.plus(Duration.ofHours(7)));

        assertThat(verdict.atRisk()).isTrue();
        assertThat(verdict.breached()).isFalse();
    }

    @Test
    void theMarkIsNeverTurnedOffByTheEvaluator() {
        // El agente la apaga al actuar; el evaluador solo la enciende
        SlaVerdict verdict = SlaEvaluator.evaluate(sla(CREATED.plusSeconds(60), true), 70,
                CREATED.plus(Duration.ofHours(1)));

        assertThat(verdict.atRisk()).isTrue();
    }

    @Test
    void pastTheResolutionDueDateIsBreachedAndAtRisk() {
        SlaVerdict verdict = SlaEvaluator.evaluate(sla(CREATED.plusSeconds(60), false), 70,
                RESOLUTION_DUE.plus(Duration.ofHours(1)));

        assertThat(verdict.breached()).isTrue();
        assertThat(verdict.atRisk()).isTrue();
        assertThat(verdict.consumedPct()).isGreaterThan(new BigDecimal("100"));
    }

    @Test
    void noFirstResponseAfterTheResponseDueDateIsBreached() {
        SlaVerdict late = SlaEvaluator.evaluate(sla(null, false), 70, RESPONSE_DUE.plusSeconds(1));
        SlaVerdict onTime = SlaEvaluator.evaluate(sla(null, false), 70, RESPONSE_DUE.minusSeconds(1));

        assertThat(late.breached()).isTrue();
        assertThat(onTime.breached()).isFalse();
    }

    @Test
    void aLateFirstResponseCountsAsBreachedEvenIfItHappened() {
        SlaVerdict verdict = SlaEvaluator.evaluate(sla(RESPONSE_DUE.plusSeconds(5), false), 70,
                CREATED.plus(Duration.ofHours(2)));

        assertThat(verdict.breached()).isTrue();
    }

    @Test
    void anEmptyTimeWindowCountsAsFullyConsumed() {
        assertThat(SlaEvaluator.consumedPct(CREATED, CREATED, CREATED)).isEqualByComparingTo("100");
    }

    @Test
    void aClockBeforeCreationConsumesNothing() {
        assertThat(SlaEvaluator.consumedPct(CREATED, RESOLUTION_DUE, CREATED.minusSeconds(30)))
                .isEqualByComparingTo("0");
    }
}
