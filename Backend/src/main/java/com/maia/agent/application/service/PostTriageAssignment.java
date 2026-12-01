package com.maia.agent.application.service;

import com.maia.agent.domain.model.AgentTicket;

/**
 * Paso que sigue a un triage confiable. Corre dentro de la misma transaccion del triage:
 * si la asignacion falla, tambien se revierte la clasificacion y el ticket queda en NEW para reintentar.
 */
@FunctionalInterface
public interface PostTriageAssignment {

    /** Devuelve true si el ticket quedo asignado a un tecnico. */
    boolean assignAfterTriage(AgentTicket ticket);
}
