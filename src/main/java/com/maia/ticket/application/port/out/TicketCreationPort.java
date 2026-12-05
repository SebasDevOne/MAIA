package com.maia.ticket.application.port.out;

import com.maia.ticket.application.TicketCreationService.CreatedTicket;

/** HU-04: define la verificacion del solicitante y la persistencia del ticket e historial. */
public interface TicketCreationPort {

    boolean isActiveRequester(long userId);

    CreatedTicket insert(long userId, String title, String description);

    void recordCreation(long ticketId, long userId);
}
