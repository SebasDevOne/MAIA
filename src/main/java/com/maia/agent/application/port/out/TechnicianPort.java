package com.maia.agent.application.port.out;

import com.maia.agent.domain.model.TechnicianWorkload;
import com.maia.agent.domain.model.TechnicianCandidate;
import java.util.List;
import java.util.Optional;

/** Tecnicos elegibles para una categoria y un nivel, con su carga vigente. */
public interface TechnicianPort {

    List<TechnicianCandidate> findEligible(Long categoryId, int minSupportLevel);

    /**
     * Bloquea la fila del tecnico (SELECT ... FOR UPDATE) hasta el fin de la transaccion y vuelve a leer su
     * elegibilidad y su carga. Asi dos asignaciones simultaneas no pasan su capacidad.
     */
    Optional<TechnicianCandidate> lockAndReload(long technicianId, Long categoryId, int minSupportLevel);

    /**
     * Bloquea la fila del tecnico y devuelve su situacion, cumpla o no los filtros de elegibilidad.
     * Vacio si no es un tecnico.
     */
    Optional<TechnicianWorkload> lockWorkload(long technicianId);
}
