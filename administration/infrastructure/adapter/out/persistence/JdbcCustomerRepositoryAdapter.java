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
            SELECT c.id, c.name, c.tax_id, c.customer_type_id, ct.name AS type_name,
                   ct.priority_factor, c.active
            FROM customer c
            LEFT JOIN customer_type ct ON ct.id = c.customer_type_id
            """;

    private static final RowMapper<Customer> MAPPER = (rs, rowNum) -> new Customer(
            rs.getLong("id"),
            rs.getString("name"),
            rs.getString("tax_id"),
            rs.getObject("customer_type_id", Long.class),
            rs.getString("type_name"),
            rs.getBigDecimal("priority_factor"),
            rs.getBoolean("active"));

    private final JdbcTemplate jdbc;

    JdbcCustomerRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Customer> findAllActive() {
        return jdbc.query(SELECT + " WHERE c.active ORDER BY c.id", MAPPER);
    }

    @Override
    public Optional<Customer> findActiveById(Long id) {
        return jdbc.query(SELECT + " WHERE c.id = ? AND c.active", MAPPER, id).stream().findFirst();
    }

    @Override
    public boolean existsByTaxId(String taxId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM customer WHERE tax_id = ?)", Boolean.class, taxId));
    }

    @Override
    public boolean existsByTaxIdExceptId(String taxId, Long id) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM customer WHERE tax_id = ? AND id <> ?)", Boolean.class, taxId, id));
    }

    @Override
    public Long insert(String name, String taxId, Long customerTypeId) {
        return jdbc.queryForObject(
                "INSERT INTO customer (name, tax_id, customer_type_id) VALUES (?, ?, ?) RETURNING id",
                Long.class, name, taxId, customerTypeId);
    }

    @Override
    public boolean update(Long id, String name, String taxId, Long customerTypeId) {
        return jdbc.update("UPDATE customer SET name = ?, tax_id = ?, customer_type_id = ? WHERE id = ? AND active",
                name, taxId, customerTypeId, id) > 0;
    }

    @Override
    public boolean hasOpenTickets(Long id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(
                    SELECT 1
                    FROM ticket t
                    JOIN requester r ON r.user_id = t.requester_id
                    JOIN ticket_status s ON s.id = t.status_id
                    WHERE r.customer_id = ? AND t.active AND NOT s.is_final
                )
                """, Boolean.class, id));
    }

    @Override
    public boolean deactivate(Long id) {
        return jdbc.update("UPDATE customer SET active = FALSE WHERE id = ? AND active", id) > 0;
    }
}
