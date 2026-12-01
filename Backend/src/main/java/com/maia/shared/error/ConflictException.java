package com.maia.shared.error;

/** La operacion choca con el estado actual (409). */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(409, message, null);
    }

    public ConflictException(String message, String field) {
        super(409, message, field);
    }
}
