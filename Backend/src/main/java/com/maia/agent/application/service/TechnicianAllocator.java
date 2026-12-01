package com.maia.agent.application.service;

import com.maia.agent.application.port.out.TechnicianPort;
import com.maia.agent.domain.model.TechnicianCandidate;
import com.maia.agent.domain.model.TechnicianSelector;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Elige y reserva un tecnico (HU-12). Recorre los candidatos en orden de preferencia, bloquea la fila de cada
 * uno y vuelve a medir su carga: si otra transaccion lo lleno mientras tanto, pasa al siguiente.
 * El bloqueo dura hasta el commit, que es cuando ya existe la nueva asignacion.
 */
public class TechnicianAllocator {

    private final TechnicianPort technicians;

    public TechnicianAllocator(TechnicianPort technicians) {
        this.technicians = technicians;
    }

    public Optional<Allocation> allocate(Long categoryId, int minSupportLevel, Set<Long> excludedTechnicians) {
        List<TechnicianCandidate> eligible = technicians.findEligible(categoryId, minSupportLevel);
        List<TechnicianCandidate> ranked = TechnicianSelector.rank(eligible, excludedTechnicians);
        for (TechnicianCandidate candidate : ranked) {
            Optional<TechnicianCandidate> locked =
                    technicians.lockAndReload(candidate.technicianId(), categoryId, minSupportLevel);
            if (locked.isPresent() && locked.get().hasCapacity()) {
                return Optional.of(new Allocation(locked.get(), eligible.size(), ranked.size()));
            }
        }
        return Optional.empty();
    }

    /** Tecnico reservado y cuantos candidatos habia (para justificar la decision). */
    public record Allocation(TechnicianCandidate technician, int eligibleCount, int withCapacityCount) {
    }
}
