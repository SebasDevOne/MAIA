package com.maia.agent.domain.model;

/** Categoria activa con el nivel minimo de soporte que exige. */
public record Category(Long id, String name, int minSupportLevel) {
}
