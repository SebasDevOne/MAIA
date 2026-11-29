package com.maia.agent.application.exception;

import com.maia.shared.error.NotFoundException;

public class TechnicianNotFoundException extends NotFoundException {

    public TechnicianNotFoundException(Long id) {
        super("Tecnico " + id + " no encontrado");
    }
}
