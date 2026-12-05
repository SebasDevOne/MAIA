package com.maia.ticket.application;

import com.maia.shared.event.TicketCreatedEvent;
import com.maia.ticket.application.port.out.TicketCreationPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketCreationService {

    private final TicketCreationPort tickets;
    private final ApplicationEventPublisher events;

    public TicketCreationService(TicketCreationPort tickets, ApplicationEventPublisher events) {
        this.tickets = tickets;
        this.events = events;
    }

    /** HU-04: registra el ticket NEW y su historial y publica el evento en la transaccion. */
    @Transactional
    public CreatedTicket create(long userId, String title, String description) {
        if (!tickets.isActiveRequester(userId)) {
            throw new InactiveRequesterException();
        }
        CreatedTicket ticket = tickets.insert(userId, title, description);
        tickets.recordCreation(ticket.id(), userId);
        events.publishEvent(new TicketCreatedEvent(ticket.id()));
        return ticket;
    }

    public record CreatedTicket(long id, String code, String status, String title, String description) {
    }

    public static class InactiveRequesterException extends RuntimeException {
        public InactiveRequesterException() {
            super("El usuario no tiene un solicitante activo");
        }
    }
}
