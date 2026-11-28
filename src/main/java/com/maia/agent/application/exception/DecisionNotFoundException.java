package com.maia.agent.application.exception;

public class DecisionNotFoundException extends RuntimeException {

    public DecisionNotFoundException(Long id) {
        super("Decision " + id + " no encontrada");
    }
}
