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
                SELECT ts.technician_id, ts.category_id, c.category_name AS category_name, ts.technician_skill_level
                FROM technician_skill ts
                JOIN category c ON c.category_id = ts.category_id
                WHERE ts.technician_id = ? AND ts.technician_skill_active AND c.category_active
                ORDER BY c.category_name
                """, (rs, rowNum) -> new TechnicianSkill(rs.getLong("technician_id"), rs.getLong("category_id"),
                rs.getString("category_name"), rs.getInt("technician_skill_level")), technicianId);
    }

    @Override
    public void upsert(Long technicianId, Long categoryId, int skillLevel) {
        // Una sola sentencia: crea la especialidad o reactiva la que estaba dada de baja
        jdbc.update("""
                INSERT INTO technician_skill (technician_id, category_id, technician_skill_level, technician_skill_active)
                VALUES (?, ?, ?, TRUE)
                ON CONFLICT (technician_id, category_id)
                DO UPDATE SET technician_skill_level = EXCLUDED.technician_skill_level, technician_skill_active = TRUE
                """, technicianId, categoryId, skillLevel);
    }

    @Override
    public boolean deactivate(Long technicianId, Long categoryId) {
        return jdbc.update("""
                UPDATE technician_skill SET technician_skill_active = FALSE
                WHERE technician_id = ? AND category_id = ? AND technician_skill_active
                """, technicianId, categoryId) > 0;
    }
}
