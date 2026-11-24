package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.StatusTransitionPort;
import com.maia.agent.domain.model.TicketStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Consulta ticket_status_transition en cada uso: si un admin ajusta el catalogo, aplica de inmediato. */
@Component
class JpaStatusTransitionAdapter implements StatusTransitionPort {

    private final TicketStatusCatalog statuses;

    @PersistenceContext
    private EntityManager entityManager;

    JpaStatusTransitionAdapter(TicketStatusCatalog statuses) {
        this.statuses = statuses;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isAllowedForAgent(TicketStatus from, TicketStatus to) {
        Number count = (Number) entityManager.createNativeQuery("""
                        SELECT count(*) FROM ticket_status_transition
                        WHERE from_status_id = :from AND to_status_id = :to AND actor = 'AGENT'
                        """)
                .setParameter("from", statuses.idOf(from))
                .setParameter("to", statuses.idOf(to))
                .getSingleResult();
        return count.longValue() > 0;
    }
}
