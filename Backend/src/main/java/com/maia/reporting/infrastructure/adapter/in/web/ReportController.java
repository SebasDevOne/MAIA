package com.maia.reporting.infrastructure.adapter.in.web;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Indicadores de la mesa de ayuda y carga de los tecnicos. Solo lectura, para ADMIN y SUPERVISOR. */
@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
class ReportController {

    private final JdbcClient jdbc;

    ReportController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/summary")
    @Transactional(readOnly = true)
    Summary summary() {
        Map<String, Long> byStatus = counts("""
                SELECT s.ticket_status_name AS label, count(t.ticket_id) AS total
                FROM ticket_status s
                LEFT JOIN ticket t ON t.status_id = s.ticket_status_id AND t.ticket_active
                GROUP BY s.ticket_status_id ORDER BY s.ticket_status_id
                """);
        Map<String, Long> byPriority = counts("""
                SELECT p.priority_name AS label, count(t.ticket_id) AS total
                FROM priority p
                LEFT JOIN ticket t ON t.priority_id = p.priority_id AND t.ticket_active
                GROUP BY p.priority_id ORDER BY p.priority_level
                """);
        return jdbc.sql("""
                        SELECT count(*) AS total,
                               count(*) FILTER (WHERE s.ticket_status_name NOT IN ('RESOLVED', 'CLOSED')) AS open,
                               count(*) FILTER (WHERE sla.ticket_sla_at_risk) AS at_risk,
                               count(*) FILTER (WHERE sla.ticket_sla_breached) AS breached,
                               count(*) FILTER (WHERE s.ticket_status_name NOT IN ('RESOLVED', 'CLOSED')
                                   AND NOT EXISTS (SELECT 1 FROM ticket_assignment a WHERE a.ticket_id = t.ticket_id
                                                   AND a.ticket_assignment_ended_at IS NULL)) AS unassigned,
                               (SELECT count(*) FROM agent_decision d JOIN ticket x ON x.ticket_id = d.ticket_id
                                WHERE d.agent_decision_review_status = 'PENDING' AND x.ticket_active) AS pending,
                               (SELECT count(*) FROM solution_suggestion WHERE solution_suggestion_accepted) AS accepted,
                               (SELECT count(*) FROM solution_suggestion WHERE NOT solution_suggestion_accepted) AS rejected
                        FROM ticket t
                        JOIN ticket_status s ON s.ticket_status_id = t.status_id
                        LEFT JOIN ticket_sla sla ON sla.ticket_id = t.ticket_id
                        WHERE t.ticket_active
                        """)
                .query((rs, row) -> new Summary(rs.getLong("total"), rs.getLong("open"), rs.getLong("at_risk"),
                        rs.getLong("breached"), rs.getLong("unassigned"), rs.getLong("pending"),
                        rs.getLong("accepted"), rs.getLong("rejected"), byStatus, byPriority))
                .single();
    }

    @GetMapping("/technicians")
    List<TechnicianLoad> technicians() {
        return jdbc.sql("""
                        SELECT u.user_id, u.user_full_name, tc.technician_support_level, tc.technician_max_capacity,
                               tc.technician_available,
                               (SELECT count(*) FROM ticket_assignment a
                                JOIN ticket t ON t.ticket_id = a.ticket_id
                                JOIN ticket_status s ON s.ticket_status_id = t.status_id
                                WHERE a.technician_id = tc.user_id AND a.ticket_assignment_ended_at IS NULL
                                  AND NOT s.ticket_status_is_final) AS current_load
                        FROM technician tc
                        JOIN user_account u ON u.user_id = tc.user_id
                        JOIN role r ON r.role_id = u.role_id
                        WHERE u.user_active AND r.role_name = 'TECHNICIAN'
                        ORDER BY u.user_full_name, u.user_id
                        """)
                .query((rs, row) -> new TechnicianLoad(rs.getLong("user_id"), rs.getString("user_full_name"),
                        rs.getInt("technician_support_level"), rs.getInt("technician_max_capacity"),
                        rs.getInt("current_load"), rs.getBoolean("technician_available")))
                .list();
    }

    private Map<String, Long> counts(String sql) {
        Map<String, Long> result = new LinkedHashMap<>();
        jdbc.sql(sql).query(rs -> {
            result.put(rs.getString("label"), rs.getLong("total"));
        });
        return result;
    }

    record Summary(long totalTickets, long openTickets, long atRisk, long breached, long unassignedOpen,
                   long pendingReviews, long suggestionsAccepted, long suggestionsRejected,
                   Map<String, Long> byStatus, Map<String, Long> byPriority) {
    }

    record TechnicianLoad(long userId, String fullName, int supportLevel, int maxCapacity, int currentLoad,
                          boolean available) {
    }
}
