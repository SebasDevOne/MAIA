package com.maia.sla.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.maia.sla.application.port.in.EvaluateSlaUseCase.EvaluationReport;
import com.maia.sla.application.port.out.SlaTrackingPort;
import com.maia.sla.domain.model.SlaSnapshot;
import com.maia.sla.domain.model.SlaVerdict;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EvaluateSlaServiceTest {

    private static final Instant CREATED = Instant.parse("2026-11-01T10:00:00Z");
    private static final Instant NOW = CREATED.plus(Duration.ofHours(8)); // 80 % de 10 h

    private final FakeTracking tracking = new FakeTracking();
    private final EvaluateSlaService service =
            new EvaluateSlaService(tracking, Clock.fixed(NOW, ZoneOffset.UTC), 70);

    private static SlaSnapshot ticket(long id, boolean atRisk, boolean breached, Integer threshold) {
        return new SlaSnapshot(id, CREATED, CREATED.plus(Duration.ofHours(1)), CREATED.plus(Duration.ofHours(10)),
                CREATED.plusSeconds(60), true, atRisk, breached, threshold);
    }

    @Test
    void marksAtRiskTheTicketsThatPassedTheirPolicyThreshold() {
        tracking.snapshots.add(ticket(1, false, false, 70)); // 80 % >= 70 %
        tracking.snapshots.add(ticket(2, false, false, 90)); // 80 % < 90 %

        EvaluationReport report = service.evaluate();

        assertThat(report).isEqualTo(new EvaluationReport(2, 1, 0, 1));
        assertThat(tracking.applied.keySet()).containsExactly(1L);
        assertThat(tracking.applied.get(1L).atRisk()).isTrue();
    }

    @Test
    void aTicketWithoutPriorityUsesTheDefaultThreshold() {
        tracking.snapshots.add(ticket(3, false, false, null)); // 80 % >= 70 % por defecto

        assertThat(service.evaluate().newlyAtRisk()).isEqualTo(1);
    }

    @Test
    void doesNotWriteWhenNothingChanged() {
        tracking.snapshots.add(ticket(4, true, false, 70)); // ya marcado, sin cambios

        EvaluationReport report = service.evaluate();

        assertThat(report.updated()).isZero();
        assertThat(tracking.applied).isEmpty();
    }

    @Test
    void recordsBreachAndDerivedFirstResponse() {
        SlaSnapshot overdue = new SlaSnapshot(5L, CREATED.minus(Duration.ofHours(20)),
                CREATED.minus(Duration.ofHours(19)), CREATED.minus(Duration.ofHours(10)),
                CREATED.minus(Duration.ofHours(18)), false, true, false, 70);
        tracking.snapshots.add(overdue);

        EvaluationReport report = service.evaluate();

        assertThat(report.breached()).isEqualTo(1);
        assertThat(tracking.applied.get(5L).breached()).isTrue();
        assertThat(tracking.applied.get(5L).firstResponseAt()).isEqualTo(CREATED.minus(Duration.ofHours(18)));
    }

    @Test
    void oneFailingTicketDoesNotStopTheOthers() {
        tracking.snapshots.add(ticket(6, false, false, 70));
        tracking.snapshots.add(ticket(7, false, false, 70));
        tracking.failFor = 6L;

        EvaluationReport report = service.evaluate();

        assertThat(report.updated()).isEqualTo(1);
        assertThat(tracking.applied.keySet()).containsExactly(7L);
    }

    @Test
    void rejectsAnInvalidDefaultThreshold() {
        assertThatThrownBy(() -> new EvaluateSlaService(tracking, Clock.systemUTC(), 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EvaluateSlaService(tracking, Clock.systemUTC(), 101))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static class FakeTracking implements SlaTrackingPort {
        final List<SlaSnapshot> snapshots = new ArrayList<>();
        final Map<Long, SlaVerdict> applied = new LinkedHashMap<>();
        Long failFor;

        @Override
        public List<SlaSnapshot> findActive() {
            return snapshots;
        }

        @Override
        public void apply(Long ticketId, SlaVerdict verdict) {
            if (ticketId.equals(failFor)) {
                throw new IllegalStateException("fallo simulado");
            }
            applied.put(ticketId, verdict);
        }
    }
}
