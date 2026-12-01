package com.maia.agent.application.port.in;

/** HU-10: clasifica y prioriza un ticket nuevo. Idempotente: si ya no esta en NEW no hace nada. */
public interface TriageTicketUseCase {

    void triage(Long ticketId);
}
