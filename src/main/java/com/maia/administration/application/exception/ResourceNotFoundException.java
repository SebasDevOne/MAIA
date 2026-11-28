package com.maia.administration.application.exception;

/** El recurso pedido no existe o esta inactivo (borrado logico). Se responde 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
