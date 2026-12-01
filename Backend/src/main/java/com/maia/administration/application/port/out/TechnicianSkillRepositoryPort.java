package com.maia.administration.application.port.out;

import com.maia.administration.domain.model.TechnicianSkill;
import java.util.List;

public interface TechnicianSkillRepositoryPort {

    /** Especialidades activas del tecnico cuya categoria tambien esta activa. */
    List<TechnicianSkill> findActiveByTechnician(Long technicianId);

    void upsert(Long technicianId, Long categoryId, int skillLevel);

    boolean deactivate(Long technicianId, Long categoryId);
}
