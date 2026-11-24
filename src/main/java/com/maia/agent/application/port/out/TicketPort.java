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

    /**
     * Tickets activos en NEW que toca triar de nuevo: los que nunca fallaron y se crearon antes de
     * {@code createdBefore} (evento perdido), y los que fallaron y ya cumplieron su espera ({@code now}).
     */
    List<Long> findStaleNewTicketIds(Instant createdBefore, Instant now, int limit);
}
