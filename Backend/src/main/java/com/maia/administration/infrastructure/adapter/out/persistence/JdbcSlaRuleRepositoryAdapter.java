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
            SELECT sp.sla_policy_id, sp.priority_id, p.priority_name AS priority_name, sp.sla_policy_response_minutes, sp.sla_policy_resolution_minutes,
                   sp.sla_policy_alert_threshold_pct, sp.sla_policy_escalation_threshold_pct, sp.sla_policy_max_auto_reassignments
            FROM sla_policy sp
            JOIN priority p ON p.priority_id = sp.priority_id
            """;

    private static final RowMapper<SlaRule> MAPPER = (rs, rowNum) -> new SlaRule(
            rs.getLong("sla_policy_id"),
            rs.getLong("priority_id"),
            rs.getString("priority_name"),
            rs.getInt("sla_policy_response_minutes"),
            rs.getInt("sla_policy_resolution_minutes"),
            rs.getInt("sla_policy_alert_threshold_pct"),
            rs.getInt("sla_policy_escalation_threshold_pct"),
            rs.getInt("sla_policy_max_auto_reassignments"));

    private final JdbcTemplate jdbc;

    JdbcSlaRuleRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SlaRule> findAll() {
        return jdbc.query(SELECT + " ORDER BY p.priority_level", MAPPER);
    }

    @Override
    public Optional<SlaRule> findById(Long id) {
        return jdbc.query(SELECT + " WHERE sp.sla_policy_id = ?", MAPPER, id).stream().findFirst();
    }

    @Override
    public boolean priorityExists(Long priorityId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM priority WHERE priority_id = ?)", Boolean.class, priorityId));
    }

    @Override
    public boolean existsByPriorityId(Long priorityId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM sla_policy WHERE priority_id = ?)", Boolean.class, priorityId));
    }

    @Override
    public SlaRule insert(SlaRule rule) {
        Long id = jdbc.queryForObject("""
                INSERT INTO sla_policy (priority_id, sla_policy_response_minutes, sla_policy_resolution_minutes, sla_policy_alert_threshold_pct,
                                        sla_policy_escalation_threshold_pct, sla_policy_max_auto_reassignments)
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING sla_policy_id
                """, Long.class, rule.priorityId(), rule.responseMinutes(), rule.resolutionMinutes(),
                rule.alertThresholdPct(), rule.escalationThresholdPct(), rule.maxAutoReassignments());
        return findById(id).orElseThrow();
    }

    @Override
    public boolean update(SlaRule rule) {
        return jdbc.update("""
                UPDATE sla_policy
                SET sla_policy_response_minutes = ?, sla_policy_resolution_minutes = ?, sla_policy_alert_threshold_pct = ?,
                    sla_policy_escalation_threshold_pct = ?, sla_policy_max_auto_reassignments = ?
                WHERE sla_policy_id = ?
                """, rule.responseMinutes(), rule.resolutionMinutes(), rule.alertThresholdPct(),
                rule.escalationThresholdPct(), rule.maxAutoReassignments(), rule.id()) > 0;
    }
}
