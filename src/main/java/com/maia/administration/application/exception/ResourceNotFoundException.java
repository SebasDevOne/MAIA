package com.maia.administration.application.exception;

import com.maia.shared.error.NotFoundException;

/** El recurso pedido no existe o esta inactivo (borrado logico). Se responde 404. */
public class ResourceNotFoundException extends NotFoundException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
