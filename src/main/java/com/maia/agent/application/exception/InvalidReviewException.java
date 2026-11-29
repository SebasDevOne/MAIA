package com.maia.agent.application.exception;

import com.maia.shared.error.BadRequestException;

/** La revision pide algo que no se puede aplicar (por ejemplo, una categoria inexistente). */
public class InvalidReviewException extends BadRequestException {

    public InvalidReviewException(String message) {
        super(message);
    }
}
