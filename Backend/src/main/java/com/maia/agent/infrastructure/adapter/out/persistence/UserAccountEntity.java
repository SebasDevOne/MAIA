package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Del usuario el agente solo necesita saber si esta activo. */
@Entity
@Immutable
@Table(name = "user_account")
class UserAccountEntity {

    @Id
    @Column(name = "user_id")
    private Long id;

    @Column(name = "user_active")
    private boolean active;

    protected UserAccountEntity() {
    }

    Long getId() {
        return id;
    }

    boolean isActive() {
        return active;
    }
}
