package com.maia.agent.infrastructure.adapter.out.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.maia.agent.application.port.in.ListPendingReviewsUseCase;
import com.maia.agent.domain.model.DecisionType;
import com.maia.shared.web.PageParams;
import com.maia.shared.web.Paged;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Lectura de la bandeja: une cada decision pendiente con los datos del ticket que se muestran en la lista. */
@Repository
class JdbcPendingReviewsAdapter implements ListPendingReviewsUseCase {

    private static final String FROM = """
            FROM agent_decision d
            JOIN ticket t ON t.ticket_id = d.ticket_id
            JOIN ticket_status s ON s.ticket_status_id = t.status_id
            WHERE d.agent_decision_review_status = 'PENDING' AND t.ticket_active
            """;

    private final JdbcClient jdbc;
    private final ObjectMapper json;

    JdbcPendingReviewsAdapter(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    @Transactional(readOnly = true)
    public Paged<PendingReview> findPending(PageParams page) {
        long total = jdbc.sql("SELECT count(*) " + FROM).query(Long.class).single();
        var items = jdbc.sql("""
                        SELECT d.agent_decision_id, d.ticket_id, t.ticket_code, t.ticket_title, s.ticket_status_name,
                               d.agent_decision_type, d.agent_decision_justification, d.agent_decision_confidence,
                               d.agent_decision_review_status, d.agent_decision_payload::text AS payload,
                               d.agent_decision_created_at
                        """ + FROM + """
                        ORDER BY d.agent_decision_created_at, d.agent_decision_id
                        LIMIT :limit OFFSET :offset
                        """)
                .param("limit", page.size())
                .param("offset", page.offset())
                .query((rs, row) -> toView(rs))
                .list();
        return new Paged<>(items, total);
    }

    private PendingReview toView(ResultSet rs) throws SQLException {
        return new PendingReview(rs.getLong("agent_decision_id"), rs.getLong("ticket_id"),
                rs.getString("ticket_code"), rs.getString("ticket_title"), rs.getString("ticket_status_name"),
                DecisionType.valueOf(rs.getString("agent_decision_type")),
                rs.getString("agent_decision_justification"), rs.getBigDecimal("agent_decision_confidence"),
                rs.getString("agent_decision_review_status"), payload(rs.getString("payload")),
                rs.getObject("agent_decision_created_at", OffsetDateTime.class).toInstant());
    }

    private Map<String, Object> payload(String text) {
        try {
            return json.readValue(text, new TypeReference<>() {
            });
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("El payload de la decision no es un objeto JSON", ex);
        }
    }
}
