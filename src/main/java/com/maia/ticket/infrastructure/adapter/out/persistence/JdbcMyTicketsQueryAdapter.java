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
            SELECT t.id, t.code, t.title, s.name AS status, p.name AS priority, t.created_at, t.updated_at
            FROM ticket t
            JOIN ticket_status s ON s.id = t.status_id
            LEFT JOIN priority p ON p.id = t.priority_id
            WHERE t.requester_id = ?
              AND t.active
              AND (?::varchar IS NULL OR s.name = ?::varchar)
            ORDER BY t.created_at DESC, t.id DESC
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
                rs.getLong("id"),
                rs.getString("code"),
                rs.getString("title"),
                rs.getString("status"),
                rs.getString("priority"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getObject("updated_at", OffsetDateTime.class).toInstant()),
                requesterId, statusOrNull, statusOrNull, limit, offset);
    }
}
