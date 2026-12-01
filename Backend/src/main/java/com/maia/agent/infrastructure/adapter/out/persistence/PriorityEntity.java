package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import org.hibernate.annotations.Immutable;

/** Catalogo de prioridades y su rango de puntaje. */
@Entity
@Immutable
@Table(name = "priority")
class PriorityEntity {

    @Id
    @Column(name = "priority_id")
    private Long id;

    @Column(name = "priority_name")
    private String name;

    @Column(name = "priority_level")
    private Short level;

    @Column(name = "priority_min_score")
    private BigDecimal minScore;

    @Column(name = "priority_max_score")
    private BigDecimal maxScore;

    protected PriorityEntity() {
    }

    Long getId() {
        return id;
    }

    String getName() {
        return name;
    }

    Short getLevel() {
        return level;
    }

    BigDecimal getMinScore() {
        return minScore;
    }

    BigDecimal getMaxScore() {
        return maxScore;
    }
}
