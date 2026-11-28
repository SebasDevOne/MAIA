package com.maia.sla.domain.model;

import java.time.Instant;
import java.util.Objects;

/**
 * Foto del SLA de un ticket activo al momento de evaluarlo.
 *
 * @param alertThresholdPct umbral de alerta de la politica de su prioridad; nulo si el ticket aun no tiene
 *                          prioridad (por ejemplo, esta en revision humana con SLA provisional)
 * @param firstResponseAt   primera respuesta conocida (la guardada o la derivada del primer comentario tecnico)
 * @param firstResponseRecorded si firstResponseAt ya esta guardada en ticket_sla
 */
public record SlaSnapshot(Long ticketId, Instant createdAt, Instant responseDueAt, Instant resolutionDueAt,
                          Instant firstResponseAt, boolean firstResponseRecorded, boolean atRisk, boolean breached,
                          Integer alertThresholdPct) {

    public SlaSnapshot {
        Objects.requireNonNull(ticketId, "ticketId");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(responseDueAt, "responseDueAt");
        Objects.requireNonNull(resolutionDueAt, "resolutionDueAt");
    }
}
