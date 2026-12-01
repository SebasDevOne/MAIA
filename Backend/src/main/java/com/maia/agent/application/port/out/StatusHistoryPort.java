package com.maia.agent.application.port.out;

import com.maia.agent.domain.model.TicketStatus;

/**
 * Historial de estados. Cada cambio tiene exactamente un autor: la decision del agente (decision_id) o la persona
 * que lo hizo (changed_by).
 */
public interface StatusHistoryPort {

    void record(Long ticketId, TicketStatus from, TicketStatus to, Long decisionId, String reason);

    void recordByUser(Long ticketId, TicketStatus from, TicketStatus to, Long userId, String reason);
}
