package com.maia.agent.infrastructure.adapter.out.metrics;

import com.maia.agent.application.port.in.ScanAtRiskTicketsUseCase.ScanReport;
import com.maia.agent.application.port.out.AgentMetricsPort;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Publica las metricas del agente en Micrometer (expuestas en /actuator/metrics y /actuator/prometheus):
 * <ul>
 *   <li>maia.agent.triage{outcome}: resultado de cada triage confirmado.</li>
 *   <li>maia.agent.escalation{result}: tickets reasignados, escalados, entregados a humano, omitidos o fallidos.</li>
 *   <li>maia.agent.escalation.scans: barridos ejecutados.</li>
 * </ul>
 */
@Component
class MicrometerAgentMetrics implements AgentMetricsPort {

    static final String TRIAGE_METRIC = "maia.agent.triage";
    static final String ESCALATION_METRIC = "maia.agent.escalation";
    static final String SCANS_METRIC = "maia.agent.escalation.scans";

    private final MeterRegistry registry;

    MicrometerAgentMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void triageFinished(TriageOutcome outcome) {
        Counter.builder(TRIAGE_METRIC)
                .description("Tickets triados por el agente segun el resultado")
                .tag("outcome", outcome.name().toLowerCase(Locale.ROOT))
                .register(registry)
                .increment();
    }

    @Override
    public void escalationScanFinished(ScanReport report) {
        registry.counter(SCANS_METRIC).increment();
        count("reassigned", report.reassigned());
        count("escalated", report.escalated());
        count("handed_off", report.handedOff());
        count("skipped", report.skipped());
        count("failed", report.failed());
    }

    private void count(String result, int amount) {
        Counter counter = Counter.builder(ESCALATION_METRIC)
                .description("Tickets en riesgo procesados por el barrido segun el resultado")
                .tag("result", result)
                .register(registry);
        if (amount > 0) {
            counter.increment(amount);
        }
    }
}
