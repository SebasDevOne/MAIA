package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;

/** Llave compuesta de technician_skill. */
@Embeddable
record TechnicianSkillId(
        @Column(name = "technician_id") Long technicianId,
        @Column(name = "category_id") Long categoryId) implements Serializable {
}
