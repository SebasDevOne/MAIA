package com.maia.agent.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;

/** HU-10: priority_score = urgencia x impacto x factor, y la prioridad cuyo rango lo contiene. */
public final class PriorityCalculator {

    private PriorityCalculator() {
    }

    public static BigDecimal score(int urgency, int impact, CustomerFactor factor) {
        requireScale("urgencia", urgency);
        requireScale("impacto", impact);
        return BigDecimal.valueOf((long) urgency * impact)
                .multiply(factor.value())
                .setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Busca el rango [min, max) que contiene el puntaje. Por defensa, un puntaje por encima del ultimo rango
     * toma la prioridad mas alta y uno por debajo del primero la mas baja; un hueco en medio del catalogo
     * es un error de configuracion y se reporta.
     */
    public static PriorityRange resolve(BigDecimal score, List<PriorityRange> ranges) {
        if (ranges.isEmpty()) {
            throw new IllegalStateException("El catalogo de prioridades esta vacio");
        }
        for (PriorityRange range : ranges) {
            if (range.contains(score)) {
                return range;
            }
        }
        PriorityRange highest = ranges.stream().max(Comparator.comparing(PriorityRange::maxScore)).orElseThrow();
        if (score.compareTo(highest.maxScore()) >= 0) {
            return highest;
        }
        PriorityRange lowest = ranges.stream().min(Comparator.comparing(PriorityRange::minScore)).orElseThrow();
        if (score.compareTo(lowest.minScore()) < 0) {
            return lowest;
        }
        throw new IllegalStateException("Ningun rango de prioridad contiene el puntaje " + score.toPlainString()
                + ": hay un hueco en el catalogo");
    }

    private static void requireScale(String name, int value) {
        if (value < 1 || value > 5) {
            throw new IllegalArgumentException("La " + name + " debe estar entre 1 y 5");
        }
    }
}
