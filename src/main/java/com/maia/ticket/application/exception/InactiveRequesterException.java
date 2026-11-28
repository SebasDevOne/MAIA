package com.maia.ticket.application.exception;

public class InactiveRequesterException extends RuntimeException {
    public InactiveRequesterException() {
        super("El usuario no tiene un solicitante activo");
    }
}
