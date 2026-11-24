package com.maia.agent.application.port.out;

import com.maia.agent.domain.model.AgentTicket;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Lectura y actualizacion del ticket. Nunca crea ni borra tickets: eso es del modulo de tickets. */
public interface TicketPort {

    Optional<AgentTicket> findById(Long ticketId);

    /** Persiste los cambios; protegido por ticket.version (bloqueo optimista). */
    void save(AgentTicket ticket);

    /** Tickets activos que siguen en NEW desde antes de la fecha dada (eventos perdidos o fallidos). */
    List<Long> findStaleNewTicketIds(Instant createdBefore, int limit);
}
