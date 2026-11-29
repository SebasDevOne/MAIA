package com.maia.administration.domain.model;

import java.time.Instant;

/** Articulo de la base de conocimiento con el que el agente sugiere soluciones (HU-13). */
public record Article(Long id, Long categoryId, String categoryName, String title, String content, boolean active,
                      Instant createdAt) {
}
