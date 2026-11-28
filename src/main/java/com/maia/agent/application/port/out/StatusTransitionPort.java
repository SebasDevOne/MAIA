package com.maia.agent.application.port.out;

import com.maia.agent.domain.model.TicketStatus;

/** Transiciones permitidas para cada actor segun ticket_status_transition. */
public interface StatusTransitionPort {

    boolean isAllowedForAgent(TicketStatus from, TicketStatus to);

    boolean isAllowedForAdmin(TicketStatus from, TicketStatus to);
}
