package com.maia.shared.web;

import java.util.List;
import org.springframework.http.ResponseEntity;

/** Pagina de resultados. El cuerpo sigue siendo un arreglo y el total viaja en la cabecera X-Total-Count. */
public record Paged<T>(List<T> items, long total) {

    public static final String TOTAL_HEADER = "X-Total-Count";

    public ResponseEntity<List<T>> toResponse() {
        return ResponseEntity.ok().header(TOTAL_HEADER, String.valueOf(total)).body(items);
    }
}
