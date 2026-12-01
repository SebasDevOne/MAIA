package com.maia.agent.domain.model;

/** Estados del ticket (catalogo ticket_status). */
public enum TicketStatus {
    NEW, IN_TRIAGE, ASSIGNED, IN_PROGRESS, ESCALATED, RESOLVED, CLOSED, REOPENED
}
