package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import org.hibernate.annotations.Immutable;

/** Tipo de cliente y su factor de prioridad. */
@Entity
@Immutable
@Table(name = "customer_type")
class CustomerTypeEntity {

    @Id
    @Column(name = "customer_type_id")
    private Long id;

    @Column(name = "customer_type_name")
    private String name;

    @Column(name = "customer_type_priority_factor")
    private BigDecimal priorityFactor;

    protected CustomerTypeEntity() {
    }

    Long getId() {
        return id;
    }

    String getName() {
        return name;
    }

    BigDecimal getPriorityFactor() {
        return priorityFactor;
    }
}
