package com.maia.agent.application.exception;

import com.maia.shared.error.NotFoundException;

public class SuggestionNotFoundException extends NotFoundException {

    public SuggestionNotFoundException(Long id) {
        super("Sugerencia " + id + " no encontrada");
    }
}
