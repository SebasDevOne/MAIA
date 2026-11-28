package com.maia.agent.application.exception;

/** La revision pide algo que no se puede aplicar (por ejemplo, una categoria inexistente). */
public class InvalidReviewException extends RuntimeException {

    public InvalidReviewException(String message) {
        super(message);
    }
}
