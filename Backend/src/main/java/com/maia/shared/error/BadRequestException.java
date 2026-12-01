package com.maia.shared.error;

/** La solicitud trae un dato invalido (400). */
public class BadRequestException extends ApiException {

    public BadRequestException(String message) {
        super(400, message, null);
    }

    public BadRequestException(String message, String field) {
        super(400, message, field);
    }
}
