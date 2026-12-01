package com.maia.agent.infrastructure.adapter.in.scheduler;

import com.maia.agent.application.port.in.ReadAgentSettingsUseCase;
import com.maia.agent.application.port.in.ScanAtRiskTicketsUseCase;
import com.maia.agent.application.port.out.AgentMetricsPort;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.TriggerContext;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.stereotype.Component;

/**
 * HU-15: barrido periodico de tickets en riesgo con retraso fijo entre ejecuciones.
 * Equivale a @Scheduled(fixedDelayString = "${maia.agent.escalation.scan-interval-ms:60000}"), pero el
 * intervalo se lee de agent_setting antes de cada espera: un PUT al endpoint aplica sin reiniciar.
 */
@Component
@ConditionalOnProperty(name = "maia.agent.scheduling-enabled", havingValue = "true", matchIfMissing = true)
class EscalationScheduler implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(EscalationScheduler.class);

    private final ScanAtRiskTicketsUseCase scanAtRiskTickets;
    private final ReadAgentSettingsUseCase settings;
    private final AgentMetricsPort metrics;

    EscalationScheduler(ScanAtRiskTicketsUseCase scanAtRiskTickets, ReadAgentSettingsUseCase settings,
                        AgentMetricsPort metrics) {
        this.scanAtRiskTickets = scanAtRiskTickets;
        this.settings = settings;
        this.metrics = metrics;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addTriggerTask(this::runSafely, dynamicFixedDelay());
    }

    private Trigger dynamicFixedDelay() {
        return (TriggerContext context) -> {
            Instant lastCompletion = context.lastCompletion();
            Instant base = lastCompletion != null ? lastCompletion : context.getClock().instant();
            return base.plus(settings.escalationScanInterval());
        };
    }

    private void runSafely() {
        try {
            metrics.escalationScanFinished(scanAtRiskTickets.scan());
        } catch (RuntimeException ex) {
            log.error("Fallo el barrido de tickets en riesgo", ex);
        }
    }
}
