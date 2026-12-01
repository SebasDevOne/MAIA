package com.maia.agent.domain.model;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * HU-12: entre los tecnicos con capacidad libre gana el de menor carga;
 * desempate por mayor skill_level y luego por menor id (resultado determinista).
 */
public final class TechnicianSelector {

    static final Comparator<TechnicianCandidate> PREFERENCE = Comparator
            .comparingInt(TechnicianCandidate::currentLoad)
            .thenComparing(Comparator.comparingInt(TechnicianCandidate::skillLevel).reversed())
            .thenComparingLong(TechnicianCandidate::technicianId);

    private TechnicianSelector() {
    }

    /** Candidatos con capacidad, sin los excluidos, en orden de preferencia. */
    public static List<TechnicianCandidate> rank(Collection<TechnicianCandidate> candidates, Set<Long> excluded) {
        return candidates.stream()
                .filter(TechnicianCandidate::hasCapacity)
                .filter(c -> !excluded.contains(c.technicianId()))
                .sorted(PREFERENCE)
                .toList();
    }

    public static Optional<TechnicianCandidate> choose(Collection<TechnicianCandidate> candidates, Set<Long> excluded) {
        return rank(candidates, excluded).stream().findFirst();
    }
}
