package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Solo para bloquear la fila del tecnico; el agente no modifica tecnicos. */
@Entity
@Table(name = "technician")
class TechnicianEntity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "technician_support_level", insertable = false, updatable = false)
    private Short supportLevel;

    @Column(name = "technician_max_capacity", insertable = false, updatable = false)
    private Short maxCapacity;

    @Column(name = "technician_available", insertable = false, updatable = false)
    private boolean available;

    protected TechnicianEntity() {
    }

    Long getUserId() {
        return userId;
    }
}
