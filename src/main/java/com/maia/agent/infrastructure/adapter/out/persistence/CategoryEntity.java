package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Catalogo de categorias (lo administra otro modulo). */
@Entity
@Immutable
@Table(name = "category")
class CategoryEntity {

    @Id
    @Column(name = "id")
    private Long id;

    @Column(name = "name")
    private String name;

    @Column(name = "min_support_level")
    private Short minSupportLevel;

    @Column(name = "active")
    private boolean active;

    protected CategoryEntity() {
    }

    Long getId() {
        return id;
    }

    String getName() {
        return name;
    }

    Short getMinSupportLevel() {
        return minSupportLevel;
    }

    boolean isActive() {
        return active;
    }
}
