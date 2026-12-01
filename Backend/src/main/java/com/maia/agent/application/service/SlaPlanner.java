package com.maia.agent.application.service;

import com.maia.agent.application.port.out.ClassificationCatalogPort;
import com.maia.agent.application.port.out.SlaPolicyPort;
import com.maia.agent.application.port.out.TicketSlaPort;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.PriorityRange;
import com.maia.agent.domain.model.SlaDeadlines;
import com.maia.agent.domain.model.SlaPolicy;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Calcula y guarda los vencimientos del SLA segun la politica de la prioridad vigente del ticket. */
public class SlaPlanner {

    private static final Logger log = LoggerFactory.getLogger(SlaPlanner.class);

    private final SlaPolicyPort slaPolicies;
    private final TicketSlaPort ticketSla;
    private final ClassificationCatalogPort catalog;
    private final String provisionalPriorityName;

    public SlaPlanner(SlaPolicyPort slaPolicies, TicketSlaPort ticketSla, ClassificationCatalogPort catalog,
                      String provisionalPriorityName) {
        this.slaPolicies = slaPolicies;
        this.ticketSla = ticketSla;
        this.catalog = catalog;
        this.provisionalPriorityName = Objects.requireNonNull(provisionalPriorityName, "provisionalPriorityName");
    }

    public SlaDeadlines plan(AgentTicket ticket) {
        if (ticket.priorityId() == null) {
            throw new IllegalStateException("El ticket " + ticket.id() + " no tiene prioridad para calcular el SLA");
        }
        return planWith(ticket, ticket.priorityId());
    }

    /**
     * SLA provisional para un ticket que va a revision sin clasificar: usa la politica de la prioridad
     * provisional, pero no le asigna esa prioridad al ticket (sigue en NULL hasta que un humano decida).
     * Cuando el humano fija la prioridad y se publica TicketPriorityChangedEvent, el SLA se recalcula.
     * Devuelve el nombre de la prioridad usada, o vacio si el catalogo no la tiene.
     */
    public Optional<String> planProvisional(AgentTicket ticket) {
        Optional<PriorityRange> provisional = catalog.findPriorityRanges().stream()
                .filter(p -> provisionalPriorityName.equalsIgnoreCase(p.name()))
                .findFirst();
        if (provisional.isEmpty()) {
            // No se bloquea la revision por esto: se registra y el ticket queda sin SLA
            log.error("La prioridad provisional '{}' no existe en el catalogo; el ticket {} queda sin SLA",
                    provisionalPriorityName, ticket.id());
            return Optional.empty();
        }
        planWith(ticket, provisional.get().id());
        return Optional.of(provisional.get().name());
    }

    private SlaDeadlines planWith(AgentTicket ticket, Long priorityId) {
        SlaPolicy policy = slaPolicies.findByPriorityId(priorityId)
                .orElseThrow(() -> new IllegalStateException("La prioridad " + priorityId + " no tiene sla_policy"));
        SlaDeadlines deadlines = SlaDeadlines.from(ticket.createdAt(), policy);
        ticketSla.saveDeadlines(ticket.id(), deadlines);
        return deadlines;
    }
}
