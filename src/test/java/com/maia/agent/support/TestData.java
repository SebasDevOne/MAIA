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
                INSERT INTO user_account (role_id, user_full_name, user_email, user_password_hash)
                SELECT role_id, ?, ?, ? FROM role WHERE role_name = ? RETURNING user_id
                """, Long.class, email, email, passwordEncoder.encode(rawPassword), role);
    }

    public long category(String name, int minSupportLevel) {
        return jdbc.queryForObject(
                "INSERT INTO category (category_name, category_min_support_level) VALUES (?, ?) RETURNING category_id",
                Long.class, name, minSupportLevel);
    }

    /** Cliente con tipo (STANDARD, PREMIUM, CRITICAL) o sin tipo si customerType es null. */
    public long customer(String name, String customerType) {
        return jdbc.queryForObject("""
                INSERT INTO customer (customer_name, customer_type_id)
                VALUES (?, (SELECT customer_type_id FROM customer_type WHERE customer_type_name = ?)) RETURNING customer_id
                """, Long.class, name, customerType);
    }

    public long requester(long customerId) {
        long userId = user("CUSTOMER", "solicitante" + System.nanoTime() + "@maia.local", "x");
        jdbc.update("INSERT INTO requester (user_id, customer_id) VALUES (?, ?)", userId, customerId);
        return userId;
    }

    public long technician(int supportLevel, int maxCapacity, boolean available) {
        long userId = user("TECHNICIAN", "tecnico" + System.nanoTime() + "@maia.local", "x");
        jdbc.update("INSERT INTO technician (user_id, technician_support_level, technician_max_capacity, technician_available) VALUES (?, ?, ?, ?)",
                userId, supportLevel, maxCapacity, available);
        return userId;
    }

    public void skill(long technicianId, long categoryId, int skillLevel) {
        jdbc.update("INSERT INTO technician_skill (technician_id, category_id, technician_skill_level) VALUES (?, ?, ?)",
                technicianId, categoryId, skillLevel);
    }

    public long newTicket(long requesterId, String title) {
        return newTicket(requesterId, title, Instant.now());
    }

    public long newTicket(long requesterId, String title, Instant createdAt) {
        long ticketId = jdbc.queryForObject("""
                INSERT INTO ticket (requester_id, status_id, ticket_title, ticket_description, ticket_created_at, ticket_updated_at)
                VALUES (?, (SELECT ticket_status_id FROM ticket_status WHERE ticket_status_name = 'NEW'), ?, ?, ?, ?) RETURNING ticket_id
                """, Long.class, requesterId, title, "Descripcion de " + title,
                Timestamp.from(createdAt), Timestamp.from(createdAt));
        // Historial de creacion: autor humano (el solicitante), como lo haria el modulo de tickets
        jdbc.update("""
                INSERT INTO ticket_status_history (ticket_id, new_status_id, changed_by, ticket_status_history_reason)
                VALUES (?, (SELECT ticket_status_id FROM ticket_status WHERE ticket_status_name = 'NEW'), ?, 'Creacion')
                """, ticketId, requesterId);
        return ticketId;
    }

    /** Ticket existente en el estado dado (trabajo previo de otros modulos). */
    public long ticketInStatus(long requesterId, String status) {
        long ticketId = newTicket(requesterId, "Previo " + status);
        jdbc.update("UPDATE ticket SET status_id = (SELECT ticket_status_id FROM ticket_status WHERE ticket_status_name = ?) WHERE ticket_id = ?",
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
                INSERT INTO ticket_assignment (ticket_id, technician_id, assigned_by, ticket_assignment_assigned_at)
                VALUES (?, ?, ?, ?) RETURNING ticket_assignment_id
                """, Long.class, ticketId, technicianId, adminId, Timestamp.from(assignedAt));
    }

    public String status(long ticketId) {
        return jdbc.queryForObject(
                "SELECT s.ticket_status_name FROM ticket t JOIN ticket_status s ON s.ticket_status_id = t.status_id WHERE t.ticket_id = ?",
                String.class, ticketId);
    }

    public BigDecimal decimal(String sql, Object... args) {
        return jdbc.queryForObject(sql, BigDecimal.class, args);
    }
}
