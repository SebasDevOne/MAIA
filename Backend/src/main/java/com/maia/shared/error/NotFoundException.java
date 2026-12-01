package com.maia.shared.error;

/** El recurso no existe o el usuario no puede verlo (404). */
public class NotFoundException extends ApiException {

    public NotFoundException(String message) {
        super(404, message, null);
    }

    public NotFoundException(String message, String field) {
        super(404, message, field);
    }
}
