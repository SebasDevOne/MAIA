package com.maia.sla.infrastructure.adapter.in.scheduler;

import com.maia.sla.application.port.in.EvaluateSlaUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * HU-14: evaluacion periodica de los SLA. Corre con retraso fijo entre ejecuciones (no se solapan) y se apaga
 * con maia.agent.scheduling-enabled=false, igual que los barridos del agente. El scheduling lo activa
 * AgentSchedulingConfig con esa misma propiedad.
 */
@Component
@ConditionalOnProperty(name = "maia.agent.scheduling-enabled", havingValue = "true", matchIfMissing = true)
class SlaMonitorScheduler {

    private static final Logger log = LoggerFactory.getLogger(SlaMonitorScheduler.class);

    private final EvaluateSlaUseCase evaluateSla;

    SlaMonitorScheduler(EvaluateSlaUseCase evaluateSla) {
        this.evaluateSla = evaluateSla;
    }

    @Scheduled(fixedDelayString = "${maia.sla.monitor-interval-ms:60000}",
            initialDelayString = "${maia.sla.monitor-initial-delay-ms:15000}")
    void run() {
        try {
            evaluateSla.evaluate();
        } catch (RuntimeException ex) {
            log.error("Fallo la evaluacion periodica de SLA", ex);
        }
    }
}
