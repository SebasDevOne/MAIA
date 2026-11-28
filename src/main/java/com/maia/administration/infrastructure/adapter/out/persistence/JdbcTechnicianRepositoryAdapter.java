package com.maia.administration.infrastructure.adapter.out.persistence;

import com.maia.administration.application.port.out.TechnicianRepositoryPort;
import com.maia.administration.domain.model.Technician;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class JdbcTechnicianRepositoryAdapter implements TechnicianRepositoryPort {

    // El estado activo vive en app_user (una sola fuente de verdad); technician no tiene "active"
    private static final String SELECT = """
            SELECT u.id, u.full_name, u.email, u.phone, t.support_level, t.max_capacity, t.available, u.active
            FROM technician t
            JOIN app_user u ON u.id = t.user_id
            """;

    private static final RowMapper<Technician> MAPPER = (rs, rowNum) -> new Technician(
            rs.getLong("id"),
            rs.getString("full_name"),
            rs.getString("email"),
            rs.getString("phone"),
            rs.getInt("support_level"),
            rs.getInt("max_capacity"),
            rs.getBoolean("available"),
            rs.getBoolean("active"));

    private final JdbcTemplate jdbc;

    JdbcTechnicianRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Technician> findAllActive() {
        return jdbc.query(SELECT + " WHERE u.active ORDER BY u.id", MAPPER);
    }

    @Override
    public Optional<Technician> findActiveById(Long userId) {
        return jdbc.query(SELECT + " WHERE u.id = ? AND u.active", MAPPER, userId).stream().findFirst();
    }

    @Override
    public boolean emailExists(String email) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM app_user WHERE lower(email) = lower(?))", Boolean.class, email));
    }

    @Override
    public boolean emailExistsExceptUser(String email, Long userId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM app_user WHERE lower(email) = lower(?) AND id <> ?)",
                Boolean.class, email, userId));
    }

    @Override
    @Transactional
    public Technician insert(Technician technician, String passwordHash) {
        Long userId = jdbc.queryForObject("""
                INSERT INTO app_user (role_id, full_name, email, phone, password_hash)
                SELECT r.id, ?, ?, ?, ? FROM role r WHERE r.name = 'TECHNICIAN'
                RETURNING id
                """, Long.class, technician.fullName(), technician.email(), technician.phone(), passwordHash);
        jdbc.update("INSERT INTO technician (user_id, support_level, max_capacity, available) VALUES (?, ?, ?, ?)",
                userId, technician.supportLevel(), technician.maxCapacity(), technician.available());
        return new Technician(userId, technician.fullName(), technician.email(), technician.phone(),
                technician.supportLevel(), technician.maxCapacity(), technician.available(), true);
    }

    @Override
    @Transactional
    public boolean update(Technician technician) {
        int user = jdbc.update("UPDATE app_user SET full_name = ?, email = ?, phone = ? WHERE id = ? AND active",
                technician.fullName(), technician.email(), technician.phone(), technician.userId());
        if (user == 0) {
            return false;
        }
        return jdbc.update("UPDATE technician SET support_level = ?, max_capacity = ?, available = ? WHERE user_id = ?",
                technician.supportLevel(), technician.maxCapacity(), technician.available(),
                technician.userId()) > 0;
    }

    @Override
    public boolean hasCurrentAssignments(Long userId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM ticket_assignment WHERE technician_id = ? AND ended_at IS NULL)",
                Boolean.class, userId));
    }

    @Override
    public boolean deactivate(Long userId) {
        return jdbc.update("UPDATE app_user SET active = FALSE WHERE id = ? AND active", userId) > 0;
    }
}
