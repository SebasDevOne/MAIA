package com.maia.administration.application.exception;

/** La operacion choca con el estado actual (duplicado, registro en uso). Se responde 409. */
public class ConflictException extends com.maia.shared.error.ConflictException {

    public ConflictException(String message) {
        super(message);
    }
}
