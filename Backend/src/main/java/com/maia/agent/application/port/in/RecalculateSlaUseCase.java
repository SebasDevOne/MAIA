package com.maia.agent.application.port.in;

/** HU-10: si la prioridad del ticket cambia despues del triage, se recalculan los vencimientos del SLA. */
public interface RecalculateSlaUseCase {

    void recalculate(Long ticketId);
}
