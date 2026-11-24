package com.maia.agent.application.service;

import com.maia.agent.application.port.out.SlaPolicyPort;
import com.maia.agent.application.port.out.TicketSlaPort;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.SlaDeadlines;
import com.maia.agent.domain.model.SlaPolicy;

/** Calcula y guarda los vencimientos del SLA segun la politica de la prioridad vigente del ticket. */
public class SlaPlanner {

    private final SlaPolicyPort slaPolicies;
    private final TicketSlaPort ticketSla;

    public SlaPlanner(SlaPolicyPort slaPolicies, TicketSlaPort ticketSla) {
        this.slaPolicies = slaPolicies;
        this.ticketSla = ticketSla;
    }

    public SlaDeadlines plan(AgentTicket ticket) {
        if (ticket.priorityId() == null) {
            throw new IllegalStateException("El ticket " + ticket.id() + " no tiene prioridad para calcular el SLA");
        }
        SlaPolicy policy = slaPolicies.findByPriorityId(ticket.priorityId())
                .orElseThrow(() -> new IllegalStateException(
                        "La prioridad " + ticket.priorityId() + " no tiene sla_policy"));
        SlaDeadlines deadlines = SlaDeadlines.from(ticket.createdAt(), policy);
        ticketSla.saveDeadlines(ticket.id(), deadlines);
        return deadlines;
    }
}
