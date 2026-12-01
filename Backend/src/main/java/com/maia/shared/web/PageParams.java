package com.maia.shared.web;

import com.maia.shared.error.BadRequestException;

/** page desde 0 y size entre 1 y 100. */
public record PageParams(int page, int size) {

    public static final int MAX_SIZE = 100;

    public PageParams {
        if (page < 0) {
            throw new BadRequestException("La pagina no puede ser negativa", "page");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new BadRequestException("El tamano de pagina debe estar entre 1 y " + MAX_SIZE, "size");
        }
    }

    public long offset() {
        return (long) page * size;
    }
}
