package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Catalogo de estados del ticket. */
@Entity
@Immutable
@Table(name = "ticket_status")
class TicketStatusEntity {

    @Id
    @Column(name = "ticket_status_id")
    private Long id;

    @Column(name = "ticket_status_name")
    private String name;

    @Column(name = "ticket_status_is_final")
    private boolean finalStatus;

    protected TicketStatusEntity() {
    }

    Long getId() {
        return id;
    }

    String getName() {
        return name;
    }

    boolean isFinalStatus() {
        return finalStatus;
    }
}
