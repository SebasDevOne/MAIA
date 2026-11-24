package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.StatusHistoryPort;
import com.maia.agent.domain.model.TicketStatus;
import java.time.Clock;
import java.util.Objects;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class JpaStatusHistoryAdapter implements StatusHistoryPort {

    private static final int MAX_REASON = 250;

    private final TicketStatusHistoryJpaRepository repository;
    private final TicketStatusCatalog statuses;
    private final Clock clock;

    JpaStatusHistoryAdapter(TicketStatusHistoryJpaRepository repository, TicketStatusCatalog statuses, Clock clock) {
        this.repository = repository;
        this.statuses = statuses;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Long ticketId, TicketStatus from, TicketStatus to, Long decisionId, String reason) {
        // Sin autor no hay historial: el agente siempre firma con la decision que causo el cambio
        Objects.requireNonNull(decisionId, "decisionId");
        String safeReason = reason == null || reason.length() <= MAX_REASON ? reason : reason.substring(0, MAX_REASON);
        repository.save(new TicketStatusHistoryEntity(ticketId, from == null ? null : statuses.idOf(from),
                statuses.idOf(to), decisionId, safeReason, clock.instant()));
    }
}
