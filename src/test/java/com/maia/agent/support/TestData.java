package com.maia.agent.support;

import java.math.BigDecimal;
import java.time.Instant;
import java.sql.Timestamp;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Crea datos de prueba con SQL directo, como lo harian los modulos de mis companeros. */
@Component
public class TestData {

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;

    public TestData(JdbcTemplate jdbc, PasswordEncoder passwordEncoder) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
    }

    public long user(String role, String email, String rawPassword) {
        return jdbc.queryForObject("""
                INSERT INTO app_user (role_id, full_name, email, password_hash)
                SELECT id, ?, ?, ? FROM role WHERE name = ? RETURNING id
                """, Long.class, email, email, passwordEncoder.encode(rawPassword), role);
    }

    public long category(String name, int minSupportLevel) {
        return jdbc.queryForObject(
                "INSERT INTO category (name, min_support_level) VALUES (?, ?) RETURNING id",
                Long.class, name, minSupportLevel);
    }

    /** Cliente con tipo (STANDARD, PREMIUM, CRITICAL) o sin tipo si customerType es null. */
    public long customer(String name, String customerType) {
        return jdbc.queryForObject("""
                INSERT INTO customer (name, customer_type_id)
                VALUES (?, (SELECT id FROM customer_type WHERE name = ?)) RETURNING id
                """, Long.class, name, customerType);
    }

    public long requester(long customerId) {
        long userId = user("CUSTOMER", "solicitante" + System.nanoTime() + "@maia.local", "x");
        jdbc.update("INSERT INTO requester (user_id, customer_id) VALUES (?, ?)", userId, customerId);
        return userId;
    }

    public long technician(int supportLevel, int maxCapacity, boolean available) {
        long userId = user("TECHNICIAN", "tecnico" + System.nanoTime() + "@maia.local", "x");
        jdbc.update("INSERT INTO technician (user_id, support_level, max_capacity, available) VALUES (?, ?, ?, ?)",
                userId, supportLevel, maxCapacity, available);
        return userId;
    }

    public void skill(long technicianId, long categoryId, int skillLevel) {
        jdbc.update("INSERT INTO technician_skill (technician_id, category_id, skill_level) VALUES (?, ?, ?)",
                technicianId, categoryId, skillLevel);
    }

    public long newTicket(long requesterId, String title) {
        return newTicket(requesterId, title, Instant.now());
    }

    public long newTicket(long requesterId, String title, Instant createdAt) {
        long ticketId = jdbc.queryForObject("""
                INSERT INTO ticket (requester_id, status_id, title, description, created_at, updated_at)
                VALUES (?, (SELECT id FROM ticket_status WHERE name = 'NEW'), ?, ?, ?, ?) RETURNING id
                """, Long.class, requesterId, title, "Descripcion de " + title,
                Timestamp.from(createdAt), Timestamp.from(createdAt));
        // Historial de creacion: autor humano (el solicitante), como lo haria el modulo de tickets
        jdbc.update("""
                INSERT INTO ticket_status_history (ticket_id, new_status_id, changed_by, reason)
                VALUES (?, (SELECT id FROM ticket_status WHERE name = 'NEW'), ?, 'Creacion')
                """, ticketId, requesterId);
        return ticketId;
    }

    /** Ticket existente en el estado dado (trabajo previo de otros modulos). */
    public long ticketInStatus(long requesterId, String status) {
        long ticketId = newTicket(requesterId, "Previo " + status);
        jdbc.update("UPDATE ticket SET status_id = (SELECT id FROM ticket_status WHERE name = ?) WHERE id = ?",
                status, ticketId);
        return ticketId;
    }

    /** Asignacion manual vigente hecha por un administrador (assigned_by), como en el modulo de tickets. */
    public long openAssignment(long technicianId, long ticketId) {
        return openAssignment(technicianId, ticketId, Instant.now());
    }

    public long openAssignment(long technicianId, long ticketId, Instant assignedAt) {
        long adminId = user("ADMIN", "admin" + System.nanoTime() + "@maia.local", "x");
        return jdbc.queryForObject("""
                INSERT INTO ticket_assignment (ticket_id, technician_id, assigned_by, assigned_at)
                VALUES (?, ?, ?, ?) RETURNING id
                """, Long.class, ticketId, technicianId, adminId, Timestamp.from(assignedAt));
    }

    public String status(long ticketId) {
        return jdbc.queryForObject(
                "SELECT s.name FROM ticket t JOIN ticket_status s ON s.id = t.status_id WHERE t.id = ?",
                String.class, ticketId);
    }

    public BigDecimal decimal(String sql, Object... args) {
        return jdbc.queryForObject(sql, BigDecimal.class, args);
    }
}
