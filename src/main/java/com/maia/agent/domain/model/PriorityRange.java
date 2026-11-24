package com.maia.agent.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

/** Prioridad del catalogo con su rango semiabierto [minScore, maxScore). */
public record PriorityRange(Long id, String name, int level, BigDecimal minScore, BigDecimal maxScore) {

    public PriorityRange {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(minScore, "minScore");
        Objects.requireNonNull(maxScore, "maxScore");
        if (minScore.compareTo(maxScore) >= 0) {
            throw new IllegalArgumentException("Rango de prioridad invalido: " + name);
        }
    }

    public boolean contains(BigDecimal score) {
        return score.compareTo(minScore) >= 0 && score.compareTo(maxScore) < 0;
    }
}
