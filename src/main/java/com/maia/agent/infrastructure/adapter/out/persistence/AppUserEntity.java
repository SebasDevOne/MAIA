package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Del usuario el agente solo necesita saber si esta activo. */
@Entity
@Immutable
@Table(name = "app_user")
class AppUserEntity {

    @Id
    @Column(name = "id")
    private Long id;

    @Column(name = "active")
    private boolean active;

    protected AppUserEntity() {
    }

    Long getId() {
        return id;
    }

    boolean isActive() {
        return active;
    }
}
