package com.maia.administration.application.port.in;

import com.maia.administration.domain.model.TechnicianSkill;
import java.util.List;

public interface ManageTechnicianSkillsUseCase {

    List<TechnicianSkill> findByTechnician(Long technicianId);

    /** Crea la especialidad o, si ya existia (activa o no), actualiza su nivel y la deja activa. */
    TechnicianSkill assign(Long technicianId, Long categoryId, int skillLevel);

    void remove(Long technicianId, Long categoryId);
}
