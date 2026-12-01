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

    // El estado activo vive en user_account (una sola fuente de verdad); technician no tiene "active"
    private static final String SELECT = """
            SELECT u.user_id, u.user_full_name, u.user_email, u.user_phone, t.technician_support_level, t.technician_max_capacity, t.technician_available, u.user_active
            FROM technician t
            JOIN user_account u ON u.user_id = t.user_id
            JOIN role r ON r.role_id = u.role_id AND r.role_name = 'TECHNICIAN'
            """;

    private static final RowMapper<Technician> MAPPER = (rs, rowNum) -> new Technician(
            rs.getLong("user_id"),
            rs.getString("user_full_name"),
            rs.getString("user_email"),
            rs.getString("user_phone"),
            rs.getInt("technician_support_level"),
            rs.getInt("technician_max_capacity"),
            rs.getBoolean("technician_available"),
            rs.getBoolean("user_active"));

    private final JdbcTemplate jdbc;

    JdbcTechnicianRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Technician> findAllActive() {
        return jdbc.query(SELECT + " WHERE u.user_active ORDER BY u.user_id", MAPPER);
    }

    @Override
    public Optional<Technician> findActiveById(Long userId) {
        return jdbc.query(SELECT + " WHERE u.user_id = ? AND u.user_active", MAPPER, userId).stream().findFirst();
    }

    @Override
    public boolean emailExists(String email) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM user_account WHERE lower(user_email) = lower(?))", Boolean.class, email));
    }

    @Override
    public boolean emailExistsExceptUser(String email, Long userId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM user_account WHERE lower(user_email) = lower(?) AND user_id <> ?)",
                Boolean.class, email, userId));
    }

    @Override
    @Transactional
    public Technician insert(Technician technician, String passwordHash) {
        Long userId = jdbc.queryForObject("""
                INSERT INTO user_account (role_id, user_full_name, user_email, user_phone, user_password_hash)
                SELECT r.role_id, ?, ?, ?, ? FROM role r WHERE r.role_name = 'TECHNICIAN'
                RETURNING user_id
                """, Long.class, technician.fullName(), technician.email(), technician.phone(), passwordHash);
        jdbc.update("INSERT INTO technician (user_id, technician_support_level, technician_max_capacity, technician_available) VALUES (?, ?, ?, ?)",
                userId, technician.supportLevel(), technician.maxCapacity(), technician.available());
        return new Technician(userId, technician.fullName(), technician.email(), technician.phone(),
                technician.supportLevel(), technician.maxCapacity(), technician.available(), true);
    }

    @Override
    @Transactional
    public boolean update(Technician technician) {
        int user = jdbc.update("UPDATE user_account SET user_full_name = ?, user_email = ?, user_phone = ? WHERE user_id = ? AND user_active",
                technician.fullName(), technician.email(), technician.phone(), technician.userId());
        if (user == 0) {
            return false;
        }
        return jdbc.update("UPDATE technician SET technician_support_level = ?, technician_max_capacity = ?, technician_available = ? WHERE user_id = ?",
                technician.supportLevel(), technician.maxCapacity(), technician.available(),
                technician.userId()) > 0;
    }

    @Override
    public boolean hasCurrentAssignments(Long userId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM ticket_assignment WHERE technician_id = ? AND ticket_assignment_ended_at IS NULL)",
                Boolean.class, userId));
    }

    @Override
    public boolean deactivate(Long userId) {
        return jdbc.update("UPDATE user_account SET user_active = FALSE WHERE user_id = ? AND user_active", userId) > 0;
    }
}
