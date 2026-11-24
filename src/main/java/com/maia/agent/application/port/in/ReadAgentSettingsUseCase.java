package com.maia.agent.application.port.in;

import java.math.BigDecimal;
import java.time.Duration;

/** Lectura tipada de la configuracion vigente. Siempre lee el valor actual: un cambio aplica sin reiniciar. */
public interface ReadAgentSettingsUseCase {

    BigDecimal confidenceThreshold();

    Duration escalationCooldown();

    Duration escalationScanInterval();

    Duration triageRecoveryAge();

    int triageMaxAttempts();
}
