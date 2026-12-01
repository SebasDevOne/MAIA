package com.maia.ticket.application.port.out;

import com.maia.ticket.domain.model.TicketComment;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Escritura del ciclo de vida del ticket. Todas las operaciones corren dentro de la transaccion del caso de uso. */
public interface TicketWorkflowPort {

    /** Bloquea la fila del ticket hasta el final de la transaccion. */
    Optional<LockedTicket> lock(long ticketId);

    /** Estados a los que el actor (TECHNICIAN, ADMIN) puede pasar desde el estado dado, segun el catalogo. */
    List<String> allowedTargets(String fromStatus, String actor);

    void changeStatus(long ticketId, String fromStatus, String toStatus, long userId, String reason, Instant now);

    void markFirstResponse(long ticketId, Instant now);

    /** Guarda la solucion, cierra la asignacion vigente y congela el resultado del SLA. */
    void resolve(long ticketId, String solution, Instant now);

    void close(long ticketId, Instant now);

    /** Limpia la resolucion y devuelve el ticket a su ultimo tecnico si sigue activo, disponible y con cupo. */
    void reopen(long ticketId, long adminId, Instant now);

    Optional<PriorityOption> findPriority(long priorityId);

    void changePriority(long ticketId, long priorityId, Instant now);

    TicketComment addComment(long ticketId, long authorId, String content, boolean internal, Instant now);

    record LockedTicket(long id, String status, Long priorityId, String priority) {
    }

    record PriorityOption(long id, String name) {
    }
}
