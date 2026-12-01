package com.maia.ticket.domain.model;

import java.time.Instant;

/** Cambio de estado. byAgent indica que lo hizo el agente (decisionId); si no, changedByName es la persona. */
public record TicketHistoryEntry(Long id, String fromStatus, String toStatus, String changedByName, boolean byAgent,
                                 Long decisionId, String reason, Instant createdAt) {
}
