package com.maia.agent.application.exception;

import com.maia.shared.error.NotFoundException;

public class TicketNotFoundException extends NotFoundException {

    public TicketNotFoundException(Long id) {
        super("Ticket " + id + " no encontrado");
    }
}
