package com.maia.agent.domain.model;

/** Situacion actual de un tecnico: si puede recibir trabajo y cuanto tiene. */
public record TechnicianWorkload(boolean active, boolean available, int currentLoad, int maxCapacity) {

    public boolean hasCapacity() {
        return currentLoad < maxCapacity;
    }
}
