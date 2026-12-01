package com.maia.agent.infrastructure.adapter.out.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import com.maia.agent.application.port.in.ScanAtRiskTicketsUseCase.ScanReport;
import com.maia.agent.application.port.out.AgentMetricsPort.TriageOutcome;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

class MicrometerAgentMetricsTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final MicrometerAgentMetrics metrics = new MicrometerAgentMetrics(registry);

    @Test
    void triageOutcomesAreCountedByTag() {
        metrics.triageFinished(TriageOutcome.ASSIGNED);
        metrics.triageFinished(TriageOutcome.ASSIGNED);
        metrics.triageFinished(TriageOutcome.RETRY_SCHEDULED);

        assertThat(count(MicrometerAgentMetrics.TRIAGE_METRIC, "outcome", "assigned")).isEqualTo(2);
        assertThat(count(MicrometerAgentMetrics.TRIAGE_METRIC, "outcome", "retry_scheduled")).isEqualTo(1);
    }

    @Test
    void scanReportIsSplitByResult() {
        metrics.escalationScanFinished(new ScanReport(6, 2, 1, 1, 1, 1));
        metrics.escalationScanFinished(new ScanReport(1, 1, 0, 0, 0, 0));

        assertThat(registry.get(MicrometerAgentMetrics.SCANS_METRIC).counter().count()).isEqualTo(2);
        assertThat(count(MicrometerAgentMetrics.ESCALATION_METRIC, "result", "reassigned")).isEqualTo(3);
        assertThat(count(MicrometerAgentMetrics.ESCALATION_METRIC, "result", "handed_off")).isEqualTo(1);
        assertThat(count(MicrometerAgentMetrics.ESCALATION_METRIC, "result", "failed")).isEqualTo(1);
    }

    private double count(String name, String tag, String value) {
        return registry.get(name).tag(tag, value).counter().count();
    }
}
