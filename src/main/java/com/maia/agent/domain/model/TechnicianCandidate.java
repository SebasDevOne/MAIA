package com.maia.agent.domain.model;

/**
 * Tecnico que ya cumple los filtros de elegibilidad de la base (usuario activo, disponible, skill activo en la
 * categoria, nivel suficiente). La carga son sus asignaciones vigentes en tickets no finales.
 */
public record TechnicianCandidate(long technicianId, int supportLevel, int skillLevel, int currentLoad,
                                  int maxCapacity) {

    public boolean hasCapacity() {
        return currentLoad < maxCapacity;
    }
}
