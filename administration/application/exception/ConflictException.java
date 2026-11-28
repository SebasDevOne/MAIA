package com.maia.administration.application.exception;

/** La operacion choca con el estado actual (duplicado, registro en uso). Se responde 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
