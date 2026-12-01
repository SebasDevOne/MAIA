package com.maia.ticket.application.port.out;

import com.maia.ticket.application.TicketCreationService.CreatedTicket;

public interface TicketCreationPort {

    boolean isActiveRequester(long userId);

    CreatedTicket insert(long userId, String title, String description);

    void recordCreation(long ticketId, long userId);
}
