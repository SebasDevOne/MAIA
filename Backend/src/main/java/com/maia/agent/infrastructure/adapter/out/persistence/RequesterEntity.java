package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Solicitante y el cliente al que pertenece. */
@Entity
@Immutable
@Table(name = "requester")
class RequesterEntity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "customer_id")
    private Long customerId;

    protected RequesterEntity() {
    }

    Long getUserId() {
        return userId;
    }

    Long getCustomerId() {
        return customerId;
    }
}
