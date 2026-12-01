package com.maia.shared.event;

import java.util.Objects;

/**
 * Lo publica el modulo de tickets (HU-04) dentro de la transaccion que crea el ticket.
 * El agente lo escucha despues del commit para clasificar y asignar.
 */
public record TicketCreatedEvent(Long ticketId) {

    public TicketCreatedEvent {
        Objects.requireNonNull(ticketId, "ticketId");
    }
}
