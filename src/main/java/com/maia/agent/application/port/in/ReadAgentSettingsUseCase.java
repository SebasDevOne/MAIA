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

    /** Puntaje minimo para que un articulo se sugiera (HU-13). */
    BigDecimal suggestionMinScore();

    /** Maximo de articulos que se sugieren por busqueda (HU-13). */
    int suggestionsMax();
}
