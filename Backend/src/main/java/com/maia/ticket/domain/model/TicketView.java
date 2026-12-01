package com.maia.ticket.domain.model;

/** Detalle del ticket mas las acciones permitidas al usuario actual. */
public record TicketView(TicketDetail ticket, TicketActions actions) {
}
