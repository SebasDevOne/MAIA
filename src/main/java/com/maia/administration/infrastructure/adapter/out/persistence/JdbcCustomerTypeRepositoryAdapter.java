package com.maia.administration.infrastructure.adapter.out.persistence;

import com.maia.administration.application.port.out.CustomerTypeRepositoryPort;
import com.maia.administration.domain.model.CustomerType;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
class JdbcCustomerTypeRepositoryAdapter implements CustomerTypeRepositoryPort {

    private static final RowMapper<CustomerType> MAPPER = (rs, rowNum) -> new CustomerType(
            rs.getLong("id"), rs.getString("name"), rs.getBigDecimal("priority_factor"), rs.getBoolean("active"));

    private final JdbcTemplate jdbc;

    JdbcCustomerTypeRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<CustomerType> findAllActive() {
        return jdbc.query("SELECT id, name, priority_factor, active FROM customer_type WHERE active ORDER BY id",
                MAPPER);
    }

    @Override
    public Optional<CustomerType> findActiveById(Long id) {
        return jdbc.query("SELECT id, name, priority_factor, active FROM customer_type WHERE id = ? AND active",
                MAPPER, id).stream().findFirst();
    }

    @Override
    public boolean existsByName(String name) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM customer_type WHERE lower(name) = lower(?))", Boolean.class, name));
    }

    @Override
    public boolean existsByNameExceptId(String name, Long id) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM customer_type WHERE lower(name) = lower(?) AND id <> ?)",
                Boolean.class, name, id));
    }

    @Override
    public CustomerType insert(CustomerType type) {
        Long id = jdbc.queryForObject(
                "INSERT INTO customer_type (name, priority_factor) VALUES (?, ?) RETURNING id",
                Long.class, type.name(), type.priorityFactor());
        return new CustomerType(id, type.name(), type.priorityFactor(), true);
    }

    @Override
    public boolean update(CustomerType type) {
        return jdbc.update("UPDATE customer_type SET name = ?, priority_factor = ? WHERE id = ? AND active",
                type.name(), type.priorityFactor(), type.id()) > 0;
    }

    @Override
    public boolean hasActiveCustomers(Long id) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM customer WHERE customer_type_id = ? AND active)", Boolean.class, id));
    }

    @Override
    public boolean deactivate(Long id) {
        return jdbc.update("UPDATE customer_type SET active = FALSE WHERE id = ? AND active", id) > 0;
    }
}
