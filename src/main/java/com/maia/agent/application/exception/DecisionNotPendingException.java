package com.maia.agent.application.exception;

public class DecisionNotPendingException extends RuntimeException {

    public DecisionNotPendingException(Long id) {
        super("Decision " + id + " no esta en estado PENDING");
    }
}
