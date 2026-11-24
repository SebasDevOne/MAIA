package com.maia.agent.application.port.out;

import com.maia.agent.domain.model.TicketStatus;

/** Historial de estados. El autor de cada cambio del agente es la decision que lo causo (decision_id). */
public interface StatusHistoryPort {

    void record(Long ticketId, TicketStatus from, TicketStatus to, Long decisionId, String reason);
}
