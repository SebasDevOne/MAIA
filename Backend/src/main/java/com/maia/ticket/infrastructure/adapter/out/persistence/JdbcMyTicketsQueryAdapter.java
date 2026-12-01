package com.maia.ticket.infrastructure.adapter.out.persistence;

import com.maia.ticket.application.port.out.MyTicketsQueryPort;
import com.maia.ticket.domain.model.MyTicket;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class JdbcMyTicketsQueryAdapter implements MyTicketsQueryPort {

    // El filtro por requester_id es lo que garantiza que cada usuario solo ve lo suyo; active = TRUE oculta
    // los tickets eliminados logicamente. LEFT JOIN: la prioridad es nula hasta el triage.
    private static final String QUERY = """
            SELECT t.ticket_id, t.ticket_code, t.ticket_title, s.ticket_status_name AS status, p.priority_name AS priority, t.ticket_created_at, t.ticket_updated_at
            FROM ticket t
            JOIN ticket_status s ON s.ticket_status_id = t.status_id
            LEFT JOIN priority p ON p.priority_id = t.priority_id
            WHERE t.requester_id = ?
              AND t.ticket_active
              AND (?::varchar IS NULL OR s.ticket_status_name = ?::varchar)
            ORDER BY t.ticket_created_at DESC, t.ticket_id DESC
            LIMIT ? OFFSET ?
            """;

    private final JdbcTemplate jdbc;

    JdbcMyTicketsQueryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MyTicket> findActiveByRequester(Long requesterId, String statusOrNull, int limit, int offset) {
        return jdbc.query(QUERY, (rs, rowNum) -> new MyTicket(
                rs.getLong("ticket_id"),
                rs.getString("ticket_code"),
                rs.getString("ticket_title"),
                rs.getString("status"),
                rs.getString("priority"),
                rs.getObject("ticket_created_at", OffsetDateTime.class).toInstant(),
                rs.getObject("ticket_updated_at", OffsetDateTime.class).toInstant()),
                requesterId, statusOrNull, statusOrNull, limit, offset);
    }

    @Override
    @Transactional(readOnly = true)
    public long countActiveByRequester(Long requesterId, String statusOrNull) {
        return jdbc.queryForObject("""
                SELECT count(*)
                FROM ticket t
                JOIN ticket_status s ON s.ticket_status_id = t.status_id
                WHERE t.requester_id = ? AND t.ticket_active
                  AND (?::varchar IS NULL OR s.ticket_status_name = ?::varchar)
                """, Long.class, requesterId, statusOrNull, statusOrNull);
    }
}
