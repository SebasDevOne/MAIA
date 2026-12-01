package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;

/** Llave compuesta de ticket_status_transition. */
@Embeddable
record TicketStatusTransitionId(
        @Column(name = "from_status_id") Long fromStatusId,
        @Column(name = "to_status_id") Long toStatusId,
        @Column(name = "ticket_status_transition_actor") String actor) implements Serializable {
}
