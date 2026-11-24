package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.domain.model.TicketStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Tuple;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Traduce entre el enum TicketStatus y los ids de ticket_status. El catalogo es fijo (semilla V2),
 * por eso se carga una vez y se guarda en memoria.
 */
@Component
class TicketStatusCatalog {

    @PersistenceContext
    private EntityManager entityManager;

    private volatile Snapshot snapshot;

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
        @SuppressWarnings("unchecked")
        List<Tuple> rows = entityManager.createNativeQuery("SELECT id, name FROM ticket_status", Tuple.class)
                .getResultList();
        Map<TicketStatus, Long> ids = new EnumMap<>(TicketStatus.class);
        Map<Long, TicketStatus> statuses = new HashMap<>();
        for (Tuple row : rows) {
            TicketStatus status = TicketStatus.valueOf(row.get("name", String.class));
            Long id = ((Number) row.get("id")).longValue();
            ids.put(status, id);
            statuses.put(id, status);
        }
        return new Snapshot(Map.copyOf(ids), Map.copyOf(statuses));
    }

    private record Snapshot(Map<TicketStatus, Long> idsByStatus, Map<Long, TicketStatus> statusesById) {
    }
}
