package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Cambio de estado permitido a un actor. */
@Entity
@Immutable
@Table(name = "ticket_status_transition")
class TicketStatusTransitionEntity {

    @EmbeddedId
    private TicketStatusTransitionId id;

    protected TicketStatusTransitionEntity() {
    }
}
