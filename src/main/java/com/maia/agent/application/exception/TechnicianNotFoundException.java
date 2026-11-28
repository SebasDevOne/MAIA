package com.maia.agent.application.exception;

public class TechnicianNotFoundException extends RuntimeException {

    public TechnicianNotFoundException(Long id) {
        super("Tecnico " + id + " no encontrado");
    }
}
