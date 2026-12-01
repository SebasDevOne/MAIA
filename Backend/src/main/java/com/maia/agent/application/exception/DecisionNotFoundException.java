package com.maia.agent.application.exception;

import com.maia.shared.error.NotFoundException;

public class DecisionNotFoundException extends NotFoundException {

    public DecisionNotFoundException(Long id) {
        super("Decision " + id + " no encontrada");
    }
}
