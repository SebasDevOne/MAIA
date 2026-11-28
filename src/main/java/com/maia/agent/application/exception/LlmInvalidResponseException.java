package com.maia.agent.application.exception;

/** Falla definitiva: el servicio respondio algo que no se puede usar. */
public class LlmInvalidResponseException extends RuntimeException {

    public LlmInvalidResponseException(String message) {
        super(message);
    }

    public LlmInvalidResponseException(String message, Throwable cause) {
        super(message, cause);
    }
}
