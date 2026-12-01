package com.maia.administration.domain.model;

/** Especialidad de un tecnico en una categoria (technician_skill), con su nivel de 1 a 5. */
public record TechnicianSkill(Long technicianId, Long categoryId, String categoryName, int skillLevel) {

    public TechnicianSkill {
        if (skillLevel < 1 || skillLevel > 5) {
            throw new IllegalArgumentException("El nivel de la especialidad debe estar entre 1 y 5");
        }
    }
}
