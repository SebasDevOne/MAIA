package com.maia.agent.application.port.out;

import com.maia.agent.application.port.in.ScanAtRiskTicketsUseCase.ScanReport;

/**
 * Metricas del agente. La capa de aplicacion solo dice que paso; el adaptador decide como se publica
 * (Micrometer / Prometheus). Se llama despues de confirmar la transaccion, para no contar lo que se revirtio.
 */
public interface AgentMetricsPort {

    void triageFinished(TriageOutcome outcome);

    void escalationScanFinished(ScanReport report);

    enum TriageOutcome {
        /** Clasificado con confianza y asignado a un tecnico. */
        ASSIGNED,
        /** Clasificado con confianza, pero sin tecnico elegible: queda en revision. */
        UNASSIGNED,
        /** Confianza menor al umbral: queda en revision. */
        LOW_CONFIDENCE,
        /** El servicio de IA respondio algo inutilizable: queda en revision. */
        INVALID_RESPONSE,
        /** El servicio de IA no respondio: el ticket sigue en NEW y se reintenta. */
        RETRY_SCHEDULED,
        /** El servicio de IA no respondio y se agotaron los intentos: queda en revision. */
        RETRIES_EXHAUSTED
    }
}
