package com.maia.administration.infrastructure.adapter.out.persistence;

import com.maia.administration.application.port.out.CustomerRepositoryPort;
import com.maia.administration.domain.model.Customer;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
class JdbcCustomerRepositoryAdapter implements CustomerRepositoryPort {

    // LEFT JOIN: un cliente sin tipo devuelve tipo y factor nulos (el agente usa el factor neutro)
    private static final String SELECT = """
            SELECT c.customer_id, c.customer_name, c.customer_tax_id, c.customer_type_id, ct.customer_type_name AS type_name,
                   ct.customer_type_priority_factor, c.customer_active
            FROM customer c
            LEFT JOIN customer_type ct ON ct.customer_type_id = c.customer_type_id
            """;

    private static final RowMapper<Customer> MAPPER = (rs, rowNum) -> new Customer(
            rs.getLong("customer_id"),
            rs.getString("customer_name"),
            rs.getString("customer_tax_id"),
            rs.getObject("customer_type_id", Long.class),
            rs.getString("type_name"),
            rs.getBigDecimal("customer_type_priority_factor"),
            rs.getBoolean("customer_active"));

    private final JdbcTemplate jdbc;

    JdbcCustomerRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Customer> findAllActive() {
        return jdbc.query(SELECT + " WHERE c.customer_active ORDER BY c.customer_id", MAPPER);
    }

    @Override
    public Optional<Customer> findActiveById(Long id) {
        return jdbc.query(SELECT + " WHERE c.customer_id = ? AND c.customer_active", MAPPER, id).stream().findFirst();
    }

    @Override
    public boolean existsByTaxId(String taxId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM customer WHERE customer_tax_id = ?)", Boolean.class, taxId));
    }

    @Override
    public boolean existsByTaxIdExceptId(String taxId, Long id) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM customer WHERE customer_tax_id = ? AND customer_id <> ?)", Boolean.class, taxId, id));
    }

    @Override
    public Long insert(String name, String taxId, Long customerTypeId) {
        return jdbc.queryForObject(
                "INSERT INTO customer (customer_name, customer_tax_id, customer_type_id) VALUES (?, ?, ?) RETURNING customer_id",
                Long.class, name, taxId, customerTypeId);
    }

    @Override
    public boolean update(Long id, String name, String taxId, Long customerTypeId) {
        return jdbc.update("UPDATE customer SET customer_name = ?, customer_tax_id = ?, customer_type_id = ? WHERE customer_id = ? AND customer_active",
                name, taxId, customerTypeId, id) > 0;
    }

    @Override
    public boolean hasOpenTickets(Long id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(
                    SELECT 1
                    FROM ticket t
                    JOIN requester r ON r.user_id = t.requester_id
                    JOIN ticket_status s ON s.ticket_status_id = t.status_id
                    WHERE r.customer_id = ? AND t.ticket_active AND NOT s.ticket_status_is_final
                )
                """, Boolean.class, id));
    }

    @Override
    public boolean deactivate(Long id) {
        return jdbc.update("UPDATE customer SET customer_active = FALSE WHERE customer_id = ? AND customer_active", id) > 0;
    }
}
