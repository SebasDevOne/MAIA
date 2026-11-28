package com.maia.sla.infrastructure.adapter.out.persistence;

import com.maia.sla.application.port.out.SlaTrackingPort;
import com.maia.sla.domain.model.SlaSnapshot;
import com.maia.sla.domain.model.SlaVerdict;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class JdbcSlaTrackingAdapter implements SlaTrackingPort {

    /**
     * Tickets activos con SLA que no son finales ni estan resueltos. El umbral sale de la politica de la
     * prioridad vigente del ticket (LEFT JOIN: sin prioridad queda nulo). La primera respuesta es la guardada o,
     * si falta, el primer comentario de un tecnico.
     */
    private static final String FIND_ACTIVE = """
            SELECT s.ticket_id,
                   t.created_at,
                   s.response_due_at,
                   s.resolution_due_at,
                   s.first_response_at AS stored_first_response_at,
                   COALESCE(s.first_response_at,
                            (SELECT MIN(c.created_at)
                             FROM ticket_comment c
                             JOIN technician tc ON tc.user_id = c.author_id
                             WHERE c.ticket_id = t.id AND c.active)) AS first_response_at,
                   s.at_risk,
                   s.breached,
                   p.alert_threshold_pct
            FROM ticket_sla s
            JOIN ticket t ON t.id = s.ticket_id
            JOIN ticket_status st ON st.id = t.status_id
            LEFT JOIN sla_policy p ON p.priority_id = t.priority_id
            WHERE t.active
              AND NOT st.is_final
              AND st.name <> 'RESOLVED'
            ORDER BY s.resolution_due_at
            """;

    // "at_risk OR ?" garantiza que este proceso solo enciende la marca: si el agente la apago entre la
    // lectura y la escritura, no se vuelve a encender por un dato viejo.
    private static final String APPLY = """
            UPDATE ticket_sla
            SET at_risk = at_risk OR ?,
                breached = ?,
                first_response_at = COALESCE(first_response_at, ?)
            WHERE ticket_id = ?
            """;

    private final JdbcTemplate jdbc;

    JdbcSlaTrackingAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SlaSnapshot> findActive() {
        return jdbc.query(FIND_ACTIVE, (rs, rowNum) -> toSnapshot(rs));
    }

    @Override
    @Transactional
    public void apply(Long ticketId, SlaVerdict verdict) {
        OffsetDateTime firstResponse = verdict.firstResponseAt() == null
                ? null : OffsetDateTime.ofInstant(verdict.firstResponseAt(), ZoneOffset.UTC);
        jdbc.update(APPLY, verdict.atRisk(), verdict.breached(), firstResponse, ticketId);
    }

    private static SlaSnapshot toSnapshot(ResultSet rs) throws SQLException {
        int threshold = rs.getInt("alert_threshold_pct");
        Integer alertThreshold = rs.wasNull() ? null : threshold;
        return new SlaSnapshot(
                rs.getLong("ticket_id"),
                instant(rs, "created_at"),
                instant(rs, "response_due_at"),
                instant(rs, "resolution_due_at"),
                instant(rs, "first_response_at"),
                instant(rs, "stored_first_response_at") != null,
                rs.getBoolean("at_risk"),
                rs.getBoolean("breached"),
                alertThreshold);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
