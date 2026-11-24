package com.maia.agent.application.port.out;

import com.maia.agent.domain.model.SlaDeadlines;

/** Seguimiento del SLA de cada ticket (ticket_sla, 1:1 con ticket). */
public interface TicketSlaPort {

    /** Crea o recalcula los vencimientos; un recalculo reinicia la marca de riesgo para que HU-14 reevalue. */
    void saveDeadlines(Long ticketId, SlaDeadlines deadlines);
}
