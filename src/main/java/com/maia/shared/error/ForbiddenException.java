package com.maia.shared.error;

/** El usuario no puede ejecutar la accion (403). */
public class ForbiddenException extends ApiException {

    public ForbiddenException(String message) {
        super(403, message, null);
    }

    public ForbiddenException(String message, String field) {
        super(403, message, field);
    }
}
