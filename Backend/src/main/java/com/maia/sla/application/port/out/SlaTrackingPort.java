package com.maia.sla.application.port.out;

import com.maia.sla.domain.model.SlaSnapshot;
import com.maia.sla.domain.model.SlaVerdict;
import java.util.List;

/** Lectura y escritura del seguimiento de SLA (ticket_sla) de los tickets activos. */
public interface SlaTrackingPort {

    /** Tickets activos, no finales y no resueltos que ya tienen SLA. */
    List<SlaSnapshot> findActive();

    /**
     * Guarda el veredicto de un ticket. Nunca apaga at_risk (eso lo hace el agente al actuar), y no pisa una
     * primera respuesta ya guardada.
     */
    void apply(Long ticketId, SlaVerdict verdict);
}
