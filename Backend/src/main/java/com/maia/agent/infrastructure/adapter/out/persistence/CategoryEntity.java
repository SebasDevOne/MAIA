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
    @Column(name = "category_id")
    private Long id;

    @Column(name = "category_name")
    private String name;

    @Column(name = "category_min_support_level")
    private Short minSupportLevel;

    @Column(name = "category_active")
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
