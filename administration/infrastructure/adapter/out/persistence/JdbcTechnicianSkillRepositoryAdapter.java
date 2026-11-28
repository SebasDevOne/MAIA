package com.maia.administration.infrastructure.adapter.out.persistence;

import com.maia.administration.application.port.out.TechnicianSkillRepositoryPort;
import com.maia.administration.domain.model.TechnicianSkill;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcTechnicianSkillRepositoryAdapter implements TechnicianSkillRepositoryPort {

    private final JdbcTemplate jdbc;

    JdbcTechnicianSkillRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<TechnicianSkill> findActiveByTechnician(Long technicianId) {
        return jdbc.query("""
                SELECT ts.technician_id, ts.category_id, c.name AS category_name, ts.skill_level
                FROM technician_skill ts
                JOIN category c ON c.id = ts.category_id
                WHERE ts.technician_id = ? AND ts.active AND c.active
                ORDER BY c.name
                """, (rs, rowNum) -> new TechnicianSkill(rs.getLong("technician_id"), rs.getLong("category_id"),
                rs.getString("category_name"), rs.getInt("skill_level")), technicianId);
    }

    @Override
    public void upsert(Long technicianId, Long categoryId, int skillLevel) {
        // Una sola sentencia: crea la especialidad o reactiva la que estaba dada de baja
        jdbc.update("""
                INSERT INTO technician_skill (technician_id, category_id, skill_level, active)
                VALUES (?, ?, ?, TRUE)
                ON CONFLICT (technician_id, category_id)
                DO UPDATE SET skill_level = EXCLUDED.skill_level, active = TRUE
                """, technicianId, categoryId, skillLevel);
    }

    @Override
    public boolean deactivate(Long technicianId, Long categoryId) {
        return jdbc.update("""
                UPDATE technician_skill SET active = FALSE
                WHERE technician_id = ? AND category_id = ? AND active
                """, technicianId, categoryId) > 0;
    }
}
