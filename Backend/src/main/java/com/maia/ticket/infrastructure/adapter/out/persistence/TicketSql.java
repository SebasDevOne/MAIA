package com.maia.ticket.infrastructure.adapter.out.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** Fragmentos y conversiones comunes de las consultas de tickets. */
final class TicketSql {

    /**
     * Tecnico responsable (alias ra): el de la asignacion vigente o, si el ticket ya esta resuelto o cerrado, el de
     * la asignacion que se cerro al resolverlo. Requiere los alias t (ticket) y s (ticket_status).
     */
    static final String FROM = """
            FROM ticket t
            JOIN ticket_status s ON s.ticket_status_id = t.status_id
            LEFT JOIN priority p ON p.priority_id = t.priority_id
            LEFT JOIN category c ON c.category_id = t.category_id
            JOIN requester rq ON rq.user_id = t.requester_id
            JOIN user_account ru ON ru.user_id = rq.user_id
            JOIN customer cu ON cu.customer_id = rq.customer_id
            LEFT JOIN ticket_sla sla ON sla.ticket_id = t.ticket_id
            LEFT JOIN LATERAL (
                SELECT a.technician_id
                FROM ticket_assignment a
                WHERE a.ticket_id = t.ticket_id
                  AND (a.ticket_assignment_ended_at IS NULL
                       OR (a.ticket_assignment_end_reason = 'RESOLVED'
                           AND s.ticket_status_name IN ('RESOLVED', 'CLOSED')))
                ORDER BY (a.ticket_assignment_ended_at IS NULL) DESC, a.ticket_assignment_assigned_at DESC,
                         a.ticket_assignment_id DESC
                LIMIT 1
            ) ra ON TRUE
            LEFT JOIN user_account tu ON tu.user_id = ra.technician_id
            """;

    private TicketSql() {
    }

    static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    static Long nullableLong(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }
}
