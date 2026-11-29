package com.maia.ticket.infrastructure.adapter.out.persistence;

import static com.maia.ticket.infrastructure.adapter.out.persistence.TicketSql.nullableLong;
import static com.maia.ticket.infrastructure.adapter.out.persistence.TicketSql.utc;

import com.maia.ticket.application.port.out.TicketWorkflowPort;
import com.maia.ticket.domain.model.TicketComment;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cada actualizacion del ticket sube ticket_version: el agente usa bloqueo optimista y asi detecta el cambio humano.
 */
@Repository
class JdbcTicketWorkflowAdapter implements TicketWorkflowPort {

    private final JdbcClient jdbc;

    JdbcTicketWorkflowAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<LockedTicket> lock(long ticketId) {
        return jdbc.sql("""
                        SELECT t.ticket_id, s.ticket_status_name, t.priority_id, p.priority_name
                        FROM ticket t
                        JOIN ticket_status s ON s.ticket_status_id = t.status_id
                        LEFT JOIN priority p ON p.priority_id = t.priority_id
                        WHERE t.ticket_id = :id AND t.ticket_active
                        FOR UPDATE OF t
                        """)
                .param("id", ticketId)
                .query((rs, row) -> new LockedTicket(rs.getLong("ticket_id"), rs.getString("ticket_status_name"),
                        nullableLong(rs, "priority_id"), rs.getString("priority_name")))
                .optional();
    }

    @Override
    public List<String> allowedTargets(String fromStatus, String actor) {
        return jdbc.sql("""
                        SELECT n.ticket_status_name
                        FROM ticket_status_transition x
                        JOIN ticket_status o ON o.ticket_status_id = x.from_status_id
                        JOIN ticket_status n ON n.ticket_status_id = x.to_status_id
                        WHERE o.ticket_status_name = :from AND x.ticket_status_transition_actor = :actor
                        ORDER BY n.ticket_status_id
                        """)
                .param("from", fromStatus)
                .param("actor", actor)
                .query(String.class)
                .list();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void changeStatus(long ticketId, String fromStatus, String toStatus, long userId, String reason,
                             Instant now) {
        jdbc.sql("""
                        UPDATE ticket
                        SET status_id = (SELECT ticket_status_id FROM ticket_status WHERE ticket_status_name = :to),
                            ticket_updated_at = :now, ticket_version = ticket_version + 1
                        WHERE ticket_id = :id
                        """)
                .param("to", toStatus).param("now", utc(now)).param("id", ticketId).update();
        jdbc.sql("""
                        INSERT INTO ticket_status_history (ticket_id, old_status_id, new_status_id, changed_by,
                                                           ticket_status_history_reason, ticket_status_history_created_at)
                        VALUES (:id,
                                (SELECT ticket_status_id FROM ticket_status WHERE ticket_status_name = :from),
                                (SELECT ticket_status_id FROM ticket_status WHERE ticket_status_name = :to),
                                :userId, left(:reason, 250), :now)
                        """)
                .param("id", ticketId).param("from", fromStatus).param("to", toStatus).param("userId", userId)
                .param("reason", reason).param("now", utc(now)).update();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void markFirstResponse(long ticketId, Instant now) {
        jdbc.sql("""
                        UPDATE ticket_sla
                        SET ticket_sla_first_response_at = COALESCE(ticket_sla_first_response_at, :now)
                        WHERE ticket_id = :id
                        """)
                .param("now", utc(now)).param("id", ticketId).update();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void resolve(long ticketId, String solution, Instant now) {
        jdbc.sql("UPDATE ticket SET ticket_solution = :solution, ticket_resolved_at = :now WHERE ticket_id = :id")
                .param("solution", solution).param("now", utc(now)).param("id", ticketId).update();
        // GREATEST: la asignacion no puede terminar antes de empezar
        jdbc.sql("""
                        UPDATE ticket_assignment
                        SET ticket_assignment_ended_at = GREATEST(:now, ticket_assignment_assigned_at),
                            ticket_assignment_end_reason = 'RESOLVED'
                        WHERE ticket_id = :id AND ticket_assignment_ended_at IS NULL
                        """)
                .param("now", utc(now)).param("id", ticketId).update();
        jdbc.sql("""
                        UPDATE ticket_sla
                        SET ticket_sla_first_response_at = COALESCE(ticket_sla_first_response_at, :now),
                            ticket_sla_breached = ticket_sla_breached OR :now > ticket_sla_resolution_due_at,
                            ticket_sla_at_risk = FALSE
                        WHERE ticket_id = :id
                        """)
                .param("now", utc(now)).param("id", ticketId).update();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void close(long ticketId, Instant now) {
        jdbc.sql("UPDATE ticket SET ticket_closed_at = :now WHERE ticket_id = :id")
                .param("now", utc(now)).param("id", ticketId).update();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void reopen(long ticketId, long adminId, Instant now) {
        jdbc.sql("UPDATE ticket SET ticket_resolved_at = NULL, ticket_closed_at = NULL WHERE ticket_id = :id")
                .param("id", ticketId).update();
        Optional<Long> previous = jdbc.sql("""
                        SELECT technician_id FROM ticket_assignment
                        WHERE ticket_id = :id AND ticket_assignment_end_reason = 'RESOLVED'
                        ORDER BY ticket_assignment_ended_at DESC, ticket_assignment_id DESC LIMIT 1
                        """)
                .param("id", ticketId).query(Long.class).optional();
        if (previous.isEmpty()) {
            return;
        }
        // Bloquear al tecnico evita pasarlo de su capacidad si en paralelo recibe otro ticket
        jdbc.sql("SELECT user_id FROM technician WHERE user_id = :id FOR UPDATE")
                .param("id", previous.get()).query(Long.class).single();
        jdbc.sql("""
                        INSERT INTO ticket_assignment (ticket_id, technician_id, assigned_by, ticket_assignment_assigned_at)
                        SELECT :ticketId, tc.user_id, :adminId, :now
                        FROM technician tc
                        JOIN user_account u ON u.user_id = tc.user_id
                        JOIN role r ON r.role_id = u.role_id
                        WHERE tc.user_id = :technicianId AND u.user_active AND r.role_name = 'TECHNICIAN'
                          AND tc.technician_available
                          AND tc.technician_max_capacity > (
                              SELECT count(*) FROM ticket_assignment a
                              JOIN ticket t ON t.ticket_id = a.ticket_id
                              JOIN ticket_status s ON s.ticket_status_id = t.status_id
                              WHERE a.technician_id = tc.user_id AND a.ticket_assignment_ended_at IS NULL
                                AND NOT s.ticket_status_is_final)
                        """)
                .param("ticketId", ticketId).param("adminId", adminId).param("now", utc(now))
                .param("technicianId", previous.get()).update();
    }

    @Override
    public Optional<PriorityOption> findPriority(long priorityId) {
        return jdbc.sql("SELECT priority_id, priority_name FROM priority WHERE priority_id = :id")
                .param("id", priorityId)
                .query((rs, row) -> new PriorityOption(rs.getLong("priority_id"), rs.getString("priority_name")))
                .optional();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void changePriority(long ticketId, long priorityId, Instant now) {
        jdbc.sql("""
                        UPDATE ticket
                        SET priority_id = :priorityId, ticket_updated_at = :now, ticket_version = ticket_version + 1
                        WHERE ticket_id = :id
                        """)
                .param("priorityId", priorityId).param("now", utc(now)).param("id", ticketId).update();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public TicketComment addComment(long ticketId, long authorId, String content, boolean internal, Instant now) {
        long id = jdbc.sql("""
                        INSERT INTO ticket_comment (ticket_id, author_id, ticket_comment_content,
                                                    ticket_comment_is_internal, ticket_comment_created_at)
                        VALUES (:ticketId, :authorId, :content, :internal, :now)
                        RETURNING ticket_comment_id
                        """)
                .param("ticketId", ticketId).param("authorId", authorId).param("content", content)
                .param("internal", internal).param("now", utc(now))
                .query(Long.class).single();
        return jdbc.sql("""
                        SELECT u.user_full_name, r.role_name FROM user_account u
                        JOIN role r ON r.role_id = u.role_id WHERE u.user_id = :id
                        """)
                .param("id", authorId)
                .query((rs, row) -> new TicketComment(id, authorId, rs.getString("user_full_name"),
                        rs.getString("role_name"), content, internal, now))
                .single();
    }
}
