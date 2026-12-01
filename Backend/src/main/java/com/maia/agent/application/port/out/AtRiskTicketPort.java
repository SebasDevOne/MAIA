package com.maia.agent.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Lectura de tickets en riesgo (at_risk lo marca HU-14; el agente solo lo consume). */
public interface AtRiskTicketPort {

    /**
     * Tickets con at_risk = true, activos, no finales, sin revision pendiente y en un estado desde el que el
     * agente puede reasignar o escalar segun ticket_status_transition. Los mas proximos a vencer primero.
     */
    List<Long> findCandidateIds(int limit);

    Optional<RiskSnapshot> findRisk(Long ticketId);

    record RiskSnapshot(Long ticketId, Instant resolutionDueAt, boolean atRisk) {
    }
}
