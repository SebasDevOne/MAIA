package com.maia.administration.application.service;

import com.maia.administration.application.exception.ResourceNotFoundException;
import com.maia.administration.application.port.in.ManageTechnicianSkillsUseCase;
import com.maia.administration.application.port.out.CategoryRepositoryPort;
import com.maia.administration.application.port.out.TechnicianRepositoryPort;
import com.maia.administration.application.port.out.TechnicianSkillRepositoryPort;
import com.maia.administration.domain.model.TechnicianSkill;
import java.util.List;

/** HU-06: especialidades (tecnico x categoria x nivel) con borrado logico (HU-07). */
public class ManageTechnicianSkillsService implements ManageTechnicianSkillsUseCase {

    private final TechnicianSkillRepositoryPort skills;
    private final TechnicianRepositoryPort technicians;
    private final CategoryRepositoryPort categories;

    public ManageTechnicianSkillsService(TechnicianSkillRepositoryPort skills, TechnicianRepositoryPort technicians,
                                         CategoryRepositoryPort categories) {
        this.skills = skills;
        this.technicians = technicians;
        this.categories = categories;
    }

    @Override
    public List<TechnicianSkill> findByTechnician(Long technicianId) {
        requireTechnician(technicianId);
        return skills.findActiveByTechnician(technicianId);
    }

    @Override
    public TechnicianSkill assign(Long technicianId, Long categoryId, int skillLevel) {
        requireTechnician(technicianId);
        String categoryName = categories.findActiveById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No se encontró una categoría activa con ID: " + categoryId))
                .name();
        TechnicianSkill skill = new TechnicianSkill(technicianId, categoryId, categoryName, skillLevel);
        skills.upsert(technicianId, categoryId, skillLevel);
        return skill;
    }

    @Override
    public void remove(Long technicianId, Long categoryId) {
        requireTechnician(technicianId);
        if (!skills.deactivate(technicianId, categoryId)) {
            throw new ResourceNotFoundException("El técnico " + technicianId
                    + " no tiene una especialidad activa en la categoría " + categoryId);
        }
    }

    private void requireTechnician(Long technicianId) {
        if (technicians.findActiveById(technicianId).isEmpty()) {
            throw new ResourceNotFoundException("No se encontró un técnico activo con ID: " + technicianId);
        }
    }
}
