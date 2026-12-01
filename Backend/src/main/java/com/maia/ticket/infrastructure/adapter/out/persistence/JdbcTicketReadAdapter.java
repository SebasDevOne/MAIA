package com.maia.ticket.infrastructure.adapter.out.persistence;

import static com.maia.ticket.infrastructure.adapter.out.persistence.TicketSql.instant;
import static com.maia.ticket.infrastructure.adapter.out.persistence.TicketSql.nullableLong;

import com.maia.shared.web.PageParams;
import com.maia.shared.web.Paged;
import com.maia.ticket.application.port.out.TicketReadPort;
import com.maia.ticket.domain.model.TicketComment;
import com.maia.ticket.domain.model.TicketDetail;
import com.maia.ticket.domain.model.TicketFilter;
import com.maia.ticket.domain.model.TicketHistoryEntry;
import com.maia.ticket.domain.model.TicketSummary;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcTicketReadAdapter implements TicketReadPort {

    private final JdbcClient jdbc;

    JdbcTicketReadAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Paged<TicketSummary> search(TicketFilter filter, PageParams page) {
        // Solo se concatenan fragmentos fijos; los valores del cliente viajan siempre como parametros
        StringBuilder where = new StringBuilder("WHERE t.ticket_active");
        Map<String, Object> params = new LinkedHashMap<>();
        add(where, params, "status", filter.status(), "s.ticket_status_name = :status");
        add(where, params, "priority", filter.priority(), "p.priority_name = :priority");
        add(where, params, "categoryId", filter.categoryId(), "t.category_id = :categoryId");
        add(where, params, "technicianId", filter.technicianId(), "ra.technician_id = :technicianId");
        add(where, params, "scope", filter.technicianScope(), "ra.technician_id = :scope");
        add(where, params, "review", filter.requiresReview(), "t.ticket_requires_review = :review");
        add(where, params, "atRisk", filter.atRisk(), "COALESCE(sla.ticket_sla_at_risk, FALSE) = :atRisk");
        add(where, params, "breached", filter.breached(), "COALESCE(sla.ticket_sla_breached, FALSE) = :breached");
        add(where, params, "unassigned", filter.unassigned(), "(ra.technician_id IS NULL) = :unassigned");
        if (filter.text() != null) {
            String pattern = "%" + filter.text().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            add(where, params, "text", pattern, "(t.ticket_title ILIKE :text OR t.ticket_code ILIKE :text)");
        }

        long total = jdbc.sql("SELECT count(*) " + TicketSql.FROM + where).params(params).query(Long.class).single();
        String order = switch (filter.sort()) {
            case RECENT -> "t.ticket_created_at DESC, t.ticket_id DESC";
            case PRIORITY -> "p.priority_level DESC NULLS LAST, sla.ticket_sla_resolution_due_at ASC NULLS LAST, t.ticket_id";
            case DUE -> "sla.ticket_sla_resolution_due_at ASC NULLS LAST, t.ticket_id";
        };
        List<TicketSummary> items = jdbc.sql("""
                        SELECT t.ticket_id, t.ticket_code, t.ticket_title, s.ticket_status_name, p.priority_name,
                               t.category_id, c.category_name, ru.user_full_name AS requester_name,
                               ra.technician_id, tu.user_full_name AS technician_name, t.ticket_requires_review,
                               sla.ticket_sla_resolution_due_at, sla.ticket_sla_at_risk, sla.ticket_sla_breached,
                               t.ticket_created_at, t.ticket_updated_at
                        """ + TicketSql.FROM + where + " ORDER BY " + order + " LIMIT :limit OFFSET :offset")
                .params(params)
                .param("limit", page.size())
                .param("offset", page.offset())
                .query((rs, row) -> summary(rs))
                .list();
        return new Paged<>(items, total);
    }

    private static void add(StringBuilder where, Map<String, Object> params, String name, Object value, String clause) {
        if (value != null) {
            where.append(" AND ").append(clause);
            params.put(name, value);
        }
    }

    private static TicketSummary summary(ResultSet rs) throws SQLException {
        return new TicketSummary(rs.getLong("ticket_id"), rs.getString("ticket_code"), rs.getString("ticket_title"),
                rs.getString("ticket_status_name"), rs.getString("priority_name"), nullableLong(rs, "category_id"),
                rs.getString("category_name"), rs.getString("requester_name"), nullableLong(rs, "technician_id"),
                rs.getString("technician_name"), rs.getBoolean("ticket_requires_review"),
                instant(rs, "ticket_sla_resolution_due_at"), rs.getBoolean("ticket_sla_at_risk"),
                rs.getBoolean("ticket_sla_breached"), instant(rs, "ticket_created_at"),
                instant(rs, "ticket_updated_at"));
    }

    @Override
    public Optional<TicketDetail> findActive(long ticketId) {
        return jdbc.sql("""
                        SELECT t.ticket_id, t.ticket_code, t.ticket_title, t.ticket_description, s.ticket_status_name,
                               t.priority_id, p.priority_name, t.category_id, c.category_name,
                               t.requester_id, ru.user_full_name AS requester_name, ru.user_email AS requester_email,
                               cu.customer_id, cu.customer_name, ra.technician_id,
                               tu.user_full_name AS technician_name, t.ticket_solution, t.ticket_requires_review,
                               sla.ticket_id AS sla_ticket_id, sla.ticket_sla_response_due_at,
                               sla.ticket_sla_resolution_due_at, sla.ticket_sla_first_response_at,
                               sla.ticket_sla_at_risk, sla.ticket_sla_breached, t.ticket_created_at,
                               t.ticket_updated_at, t.ticket_resolved_at, t.ticket_closed_at
                        """ + TicketSql.FROM + "WHERE t.ticket_id = :id AND t.ticket_active")
                .param("id", ticketId)
                .query((rs, row) -> detail(rs))
                .optional();
    }

    private static TicketDetail detail(ResultSet rs) throws SQLException {
        Long technicianId = nullableLong(rs, "technician_id");
        TicketDetail.Technician technician = technicianId == null
                ? null : new TicketDetail.Technician(technicianId, rs.getString("technician_name"));
        TicketDetail.Sla sla = nullableLong(rs, "sla_ticket_id") == null ? null : new TicketDetail.Sla(
                instant(rs, "ticket_sla_response_due_at"), instant(rs, "ticket_sla_resolution_due_at"),
                instant(rs, "ticket_sla_first_response_at"), rs.getBoolean("ticket_sla_at_risk"),
                rs.getBoolean("ticket_sla_breached"));
        TicketDetail.Requester requester = new TicketDetail.Requester(rs.getLong("requester_id"),
                rs.getString("requester_name"), rs.getString("requester_email"), rs.getLong("customer_id"),
                rs.getString("customer_name"));
        return new TicketDetail(rs.getLong("ticket_id"), rs.getString("ticket_code"), rs.getString("ticket_title"),
                rs.getString("ticket_description"), rs.getString("ticket_status_name"),
                nullableLong(rs, "priority_id"), rs.getString("priority_name"), nullableLong(rs, "category_id"),
                rs.getString("category_name"), requester, technician, rs.getString("ticket_solution"),
                rs.getBoolean("ticket_requires_review"), sla, instant(rs, "ticket_created_at"),
                instant(rs, "ticket_updated_at"), instant(rs, "ticket_resolved_at"), instant(rs, "ticket_closed_at"));
    }

    @Override
    public List<TicketHistoryEntry> history(long ticketId) {
        return jdbc.sql("""
                        SELECT h.ticket_status_history_id, o.ticket_status_name AS from_status,
                               n.ticket_status_name AS to_status, u.user_full_name, h.decision_id,
                               h.ticket_status_history_reason, h.ticket_status_history_created_at
                        FROM ticket_status_history h
                        JOIN ticket_status n ON n.ticket_status_id = h.new_status_id
                        LEFT JOIN ticket_status o ON o.ticket_status_id = h.old_status_id
                        LEFT JOIN user_account u ON u.user_id = h.changed_by
                        WHERE h.ticket_id = :id
                        ORDER BY h.ticket_status_history_id
                        """)
                .param("id", ticketId)
                .query((rs, row) -> {
                    Long decisionId = nullableLong(rs, "decision_id");
                    return new TicketHistoryEntry(rs.getLong("ticket_status_history_id"),
                            rs.getString("from_status"), rs.getString("to_status"), rs.getString("user_full_name"),
                            decisionId != null, decisionId, rs.getString("ticket_status_history_reason"),
                            instant(rs, "ticket_status_history_created_at"));
                })
                .list();
    }

    @Override
    public List<TicketComment> comments(long ticketId, boolean includeInternal) {
        return jdbc.sql("""
                        SELECT m.ticket_comment_id, m.author_id, u.user_full_name, r.role_name,
                               m.ticket_comment_content, m.ticket_comment_is_internal, m.ticket_comment_created_at
                        FROM ticket_comment m
                        JOIN user_account u ON u.user_id = m.author_id
                        JOIN role r ON r.role_id = u.role_id
                        WHERE m.ticket_id = :id AND m.ticket_comment_active
                          AND (:includeInternal OR NOT m.ticket_comment_is_internal)
                        ORDER BY m.ticket_comment_created_at, m.ticket_comment_id
                        """)
                .param("id", ticketId)
                .param("includeInternal", includeInternal)
                .query((rs, row) -> new TicketComment(rs.getLong("ticket_comment_id"), rs.getLong("author_id"),
                        rs.getString("user_full_name"), rs.getString("role_name"),
                        rs.getString("ticket_comment_content"), rs.getBoolean("ticket_comment_is_internal"),
                        instant(rs, "ticket_comment_created_at")))
                .list();
    }
}
