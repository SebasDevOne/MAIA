package com.maia.administration.infrastructure.adapter.out.persistence;

import com.maia.administration.application.port.out.SlaRuleRepositoryPort;
import com.maia.administration.domain.model.SlaRule;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
class JdbcSlaRuleRepositoryAdapter implements SlaRuleRepositoryPort {

    private static final String SELECT = """
            SELECT sp.id, sp.priority_id, p.name AS priority_name, sp.response_minutes, sp.resolution_minutes,
                   sp.alert_threshold_pct, sp.escalation_threshold_pct, sp.max_auto_reassignments
            FROM sla_policy sp
            JOIN priority p ON p.id = sp.priority_id
            """;

    private static final RowMapper<SlaRule> MAPPER = (rs, rowNum) -> new SlaRule(
            rs.getLong("id"),
            rs.getLong("priority_id"),
            rs.getString("priority_name"),
            rs.getInt("response_minutes"),
            rs.getInt("resolution_minutes"),
            rs.getInt("alert_threshold_pct"),
            rs.getInt("escalation_threshold_pct"),
            rs.getInt("max_auto_reassignments"));

    private final JdbcTemplate jdbc;

    JdbcSlaRuleRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SlaRule> findAll() {
        return jdbc.query(SELECT + " ORDER BY p.level", MAPPER);
    }

    @Override
    public Optional<SlaRule> findById(Long id) {
        return jdbc.query(SELECT + " WHERE sp.id = ?", MAPPER, id).stream().findFirst();
    }

    @Override
    public boolean priorityExists(Long priorityId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM priority WHERE id = ?)", Boolean.class, priorityId));
    }

    @Override
    public boolean existsByPriorityId(Long priorityId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM sla_policy WHERE priority_id = ?)", Boolean.class, priorityId));
    }

    @Override
    public SlaRule insert(SlaRule rule) {
        Long id = jdbc.queryForObject("""
                INSERT INTO sla_policy (priority_id, response_minutes, resolution_minutes, alert_threshold_pct,
                                        escalation_threshold_pct, max_auto_reassignments)
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING id
                """, Long.class, rule.priorityId(), rule.responseMinutes(), rule.resolutionMinutes(),
                rule.alertThresholdPct(), rule.escalationThresholdPct(), rule.maxAutoReassignments());
        return findById(id).orElseThrow();
    }

    @Override
    public boolean update(SlaRule rule) {
        return jdbc.update("""
                UPDATE sla_policy
                SET response_minutes = ?, resolution_minutes = ?, alert_threshold_pct = ?,
                    escalation_threshold_pct = ?, max_auto_reassignments = ?
                WHERE id = ?
                """, rule.responseMinutes(), rule.resolutionMinutes(), rule.alertThresholdPct(),
                rule.escalationThresholdPct(), rule.maxAutoReassignments(), rule.id()) > 0;
    }
}
