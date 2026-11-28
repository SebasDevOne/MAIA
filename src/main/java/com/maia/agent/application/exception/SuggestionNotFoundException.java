package com.maia.agent.application.exception;

public class SuggestionNotFoundException extends RuntimeException {

    public SuggestionNotFoundException(Long id) {
        super("Sugerencia " + id + " no encontrada");
    }
}
