package com.maia.agent.application.port.in;

/** HU-15: un barrido sobre los tickets en riesgo. Una transaccion por ticket; un fallo no detiene a los demas. */
public interface ScanAtRiskTicketsUseCase {

    ScanReport scan();

    record ScanReport(int candidates, int reassigned, int escalated, int handedOff, int skipped, int failed) {
    }
}
