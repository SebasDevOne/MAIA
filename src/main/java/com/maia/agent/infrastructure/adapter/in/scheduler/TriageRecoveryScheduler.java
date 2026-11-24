package com.maia.agent.infrastructure.adapter.in.scheduler;

import com.maia.agent.application.port.in.RecoverPendingTriageUseCase;
import com.maia.agent.infrastructure.config.AgentProperties;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.stereotype.Component;

/** Cada cierto tiempo retoma los tickets que se quedaron en NEW (eventos perdidos o transacciones fallidas). */
@Component
@ConditionalOnProperty(name = "maia.agent.scheduling-enabled", havingValue = "true", matchIfMissing = true)
class TriageRecoveryScheduler implements SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(TriageRecoveryScheduler.class);

    private final RecoverPendingTriageUseCase recovery;
    private final Duration interval;

    TriageRecoveryScheduler(RecoverPendingTriageUseCase recovery, AgentProperties properties) {
        this.recovery = recovery;
        this.interval = Duration.ofMillis(properties.triage().recoveryIntervalMs());
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addFixedDelayTask(this::runSafely, interval);
    }

    private void runSafely() {
        try {
            recovery.recover();
        } catch (RuntimeException ex) {
            log.error("Fallo el barrido de recuperacion de triage", ex);
        }
    }
}
