package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Especialidad de un tecnico en una categoria. */
@Entity
@Immutable
@Table(name = "technician_skill")
class TechnicianSkillEntity {

    @EmbeddedId
    private TechnicianSkillId id;

    @Column(name = "technician_skill_level")
    private Short skillLevel;

    @Column(name = "technician_skill_active")
    private boolean active;

    protected TechnicianSkillEntity() {
    }
}
