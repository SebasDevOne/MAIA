package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Cliente y su tipo (puede no tener). */
@Entity
@Immutable
@Table(name = "customer")
class CustomerEntity {

    @Id
    @Column(name = "customer_id")
    private Long id;

    @Column(name = "customer_type_id")
    private Long customerTypeId;

    protected CustomerEntity() {
    }

    Long getId() {
        return id;
    }

    Long getCustomerTypeId() {
        return customerTypeId;
    }
}
