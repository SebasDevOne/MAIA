package com.maia.ticket.application.exception;

import com.maia.shared.error.ForbiddenException;

public class InactiveRequesterException extends ForbiddenException {
    public InactiveRequesterException() {
        super("El usuario no tiene un solicitante activo");
    }
}
