package com.maia.shared.event;

import java.util.Objects;

/**
 * Lo publica quien cambie ticket.priority_id fuera del agente (p. ej. un SUPERVISOR), dentro de su transaccion.
 * El agente lo escucha despues del commit para recalcular los vencimientos del SLA.
 */
public record TicketPriorityChangedEvent(Long ticketId) {

    public TicketPriorityChangedEvent {
        Objects.requireNonNull(ticketId, "ticketId");
    }
}
