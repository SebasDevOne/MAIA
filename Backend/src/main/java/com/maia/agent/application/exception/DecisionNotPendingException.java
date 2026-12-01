package com.maia.agent.application.exception;

import com.maia.shared.error.ConflictException;

public class DecisionNotPendingException extends ConflictException {

    public DecisionNotPendingException(Long id) {
        super("Decision " + id + " no esta en estado PENDING");
    }
}
