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
            rs.getLong("customer_type_id"), rs.getString("customer_type_name"), rs.getBigDecimal("customer_type_priority_factor"), rs.getBoolean("customer_type_active"));

    private final JdbcTemplate jdbc;

    JdbcCustomerTypeRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<CustomerType> findAllActive() {
        return jdbc.query("SELECT customer_type_id, customer_type_name, customer_type_priority_factor, customer_type_active FROM customer_type WHERE customer_type_active ORDER BY customer_type_id",
                MAPPER);
    }

    @Override
    public Optional<CustomerType> findActiveById(Long id) {
        return jdbc.query("SELECT customer_type_id, customer_type_name, customer_type_priority_factor, customer_type_active FROM customer_type WHERE customer_type_id = ? AND customer_type_active",
                MAPPER, id).stream().findFirst();
    }

    @Override
    public boolean existsByName(String name) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM customer_type WHERE lower(customer_type_name) = lower(?))", Boolean.class, name));
    }

    @Override
    public boolean existsByNameExceptId(String name, Long id) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM customer_type WHERE lower(customer_type_name) = lower(?) AND customer_type_id <> ?)",
                Boolean.class, name, id));
    }

    @Override
    public CustomerType insert(CustomerType type) {
        Long id = jdbc.queryForObject(
                "INSERT INTO customer_type (customer_type_name, customer_type_priority_factor) VALUES (?, ?) RETURNING customer_type_id",
                Long.class, type.name(), type.priorityFactor());
        return new CustomerType(id, type.name(), type.priorityFactor(), true);
    }

    @Override
    public boolean update(CustomerType type) {
        return jdbc.update("UPDATE customer_type SET customer_type_name = ?, customer_type_priority_factor = ? WHERE customer_type_id = ? AND customer_type_active",
                type.name(), type.priorityFactor(), type.id()) > 0;
    }

    @Override
    public boolean hasActiveCustomers(Long id) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM customer WHERE customer_type_id = ? AND customer_active)", Boolean.class, id));
    }

    @Override
    public boolean deactivate(Long id) {
        return jdbc.update("UPDATE customer_type SET customer_type_active = FALSE WHERE customer_type_id = ? AND customer_type_active", id) > 0;
    }
}
