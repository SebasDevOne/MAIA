package com.maia.agent.application.service;

import com.maia.agent.application.exception.IllegalAgentTransitionException;
import com.maia.agent.application.port.out.StatusHistoryPort;
import com.maia.agent.application.port.out.StatusTransitionPort;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.TicketStatus;

/**
 * Unico punto por donde el agente cambia el estado de un ticket: valida contra ticket_status_transition
 * y escribe el historial con la decision como autor. Si el estado no cambia, no hay transicion ni historial.
 */
public class AgentStatusChanger {

    private final StatusTransitionPort transitions;
    private final StatusHistoryPort history;

    public AgentStatusChanger(StatusTransitionPort transitions, StatusHistoryPort history) {
        this.transitions = transitions;
        this.history = history;
    }

    public void change(AgentTicket ticket, TicketStatus target, Long decisionId, String reason) {
        TicketStatus current = ticket.status();
        if (current == target) {
            return;
        }
        if (!transitions.isAllowedForAgent(current, target)) {
            throw new IllegalAgentTransitionException(ticket.id(), current, target);
        }
        history.record(ticket.id(), current, target, decisionId, reason);
        ticket.moveTo(target);
    }

    public boolean canChange(AgentTicket ticket, TicketStatus target) {
        return ticket.status() == target || transitions.isAllowedForAgent(ticket.status(), target);
    }
}
