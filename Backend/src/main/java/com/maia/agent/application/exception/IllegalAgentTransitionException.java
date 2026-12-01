package com.maia.agent.application.exception;

import com.maia.agent.domain.model.TicketStatus;

/**
 * El agente intento un cambio de estado que no existe en ticket_status_transition para AGENT.
 * Es un error de programacion o de catalogo: se revierte la transaccion y se registra en el log.
 */
public class IllegalAgentTransitionException extends RuntimeException {

    public IllegalAgentTransitionException(Long ticketId, TicketStatus from, TicketStatus to) {
        super("Transicion no permitida para AGENT en el ticket " + ticketId + ": " + from + " -> " + to);
    }
}
