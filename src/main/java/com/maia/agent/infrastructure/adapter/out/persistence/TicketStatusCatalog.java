package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.domain.model.TicketStatus;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Traduce entre el enum TicketStatus y los ids de ticket_status. El catalogo es fijo (semilla V2),
 * por eso se carga una vez y se guarda en memoria.
 */
@Component
class TicketStatusCatalog {

    private final TicketStatusJpaRepository repository;

    private volatile Snapshot snapshot;

    TicketStatusCatalog(TicketStatusJpaRepository repository) {
        this.repository = repository;
    }

    Long idOf(TicketStatus status) {
        Long id = snapshot().idsByStatus().get(status);
        if (id == null) {
            throw new IllegalStateException("El estado " + status + " no existe en ticket_status");
        }
        return id;
    }

    TicketStatus statusOf(Long statusId) {
        TicketStatus status = snapshot().statusesById().get(statusId);
        if (status == null) {
            throw new IllegalStateException("ticket_status " + statusId + " no corresponde a un estado conocido");
        }
        return status;
    }

    private Snapshot snapshot() {
        Snapshot current = snapshot;
        if (current == null) {
            synchronized (this) {
                current = snapshot;
                if (current == null) {
                    current = load();
                    snapshot = current;
                }
            }
        }
        return current;
    }

    private Snapshot load() {
        Map<TicketStatus, Long> ids = new EnumMap<>(TicketStatus.class);
        Map<Long, TicketStatus> statuses = new HashMap<>();
        for (TicketStatusEntity row : repository.findAll()) {
            TicketStatus status = TicketStatus.valueOf(row.getName());
            ids.put(status, row.getId());
            statuses.put(row.getId(), status);
        }
        return new Snapshot(Map.copyOf(ids), Map.copyOf(statuses));
    }

    private record Snapshot(Map<TicketStatus, Long> idsByStatus, Map<Long, TicketStatus> statusesById) {
    }
}
