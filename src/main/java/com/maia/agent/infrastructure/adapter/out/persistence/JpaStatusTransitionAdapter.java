package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.StatusTransitionPort;
import com.maia.agent.domain.model.TicketStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Consulta ticket_status_transition en cada uso: si un admin ajusta el catalogo, aplica de inmediato. */
@Component
class JpaStatusTransitionAdapter implements StatusTransitionPort {

    private static final String AGENT_ACTOR = "AGENT";

    private final TicketStatusTransitionJpaRepository repository;
    private final TicketStatusCatalog statuses;

    JpaStatusTransitionAdapter(TicketStatusTransitionJpaRepository repository, TicketStatusCatalog statuses) {
        this.repository = repository;
        this.statuses = statuses;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isAllowedForAgent(TicketStatus from, TicketStatus to) {
        return repository.existsById(
                new TicketStatusTransitionId(statuses.idOf(from), statuses.idOf(to), AGENT_ACTOR));
    }
}
