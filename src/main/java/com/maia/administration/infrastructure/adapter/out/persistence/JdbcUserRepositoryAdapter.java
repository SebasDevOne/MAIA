package com.maia.administration.infrastructure.adapter.out.persistence;

import com.maia.administration.application.port.out.UserRepositoryPort;
import com.maia.administration.domain.model.UserSummary;
import com.maia.shared.security.Role;
import com.maia.shared.web.PageParams;
import com.maia.shared.web.Paged;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcUserRepositoryAdapter implements UserRepositoryPort {

    private static final String FROM = """
            FROM user_account u
            JOIN role r ON r.role_id = u.role_id
            LEFT JOIN requester rq ON rq.user_id = u.user_id AND r.role_name = 'CUSTOMER'
            LEFT JOIN customer c ON c.customer_id = rq.customer_id
            """;

    private static final String SELECT = """
            SELECT u.user_id, u.user_full_name, u.user_email, r.role_name, u.user_active, c.customer_id,
                   c.customer_name, u.user_created_at
            """ + FROM;

    private final JdbcClient jdbc;

    JdbcUserRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Paged<UserSummary> search(Role role, Boolean active, String text, PageParams page) {
        StringBuilder where = new StringBuilder("WHERE TRUE");
        Map<String, Object> params = new LinkedHashMap<>();
        if (role != null) {
            where.append(" AND r.role_name = :role");
            params.put("role", role.name());
        }
        if (active != null) {
            where.append(" AND u.user_active = :active");
            params.put("active", active);
        }
        if (text != null && !text.isBlank()) {
            // position() evita que % y _ del usuario actuen como comodines
            where.append(" AND (position(lower(:text) IN lower(u.user_full_name)) > 0"
                    + " OR position(lower(:text) IN lower(u.user_email)) > 0)");
            params.put("text", text.strip());
        }
        long total = jdbc.sql("SELECT count(*) " + FROM + where).params(params).query(Long.class).single();
        List<UserSummary> items = jdbc.sql(SELECT + where + " ORDER BY u.user_id LIMIT :limit OFFSET :offset")
                .params(params).param("limit", page.size()).param("offset", page.offset())
                .query((rs, row) -> toUser(rs)).list();
        return new Paged<>(items, total);
    }

    @Override
    public Optional<UserSummary> findById(long id) {
        return jdbc.sql(SELECT + "WHERE u.user_id = :id").param("id", id).query((rs, row) -> toUser(rs)).optional();
    }

    @Override
    public boolean emailExists(String email) {
        return jdbc.sql("SELECT EXISTS(SELECT 1 FROM user_account WHERE lower(user_email) = lower(:email))")
                .param("email", email).query(Boolean.class).single();
    }

    @Override
    public long insert(String fullName, String email, String passwordHash, Role role) {
        return jdbc.sql("""
                        INSERT INTO user_account (role_id, user_full_name, user_email, user_password_hash)
                        SELECT role_id, :fullName, :email, :hash FROM role WHERE role_name = :role
                        RETURNING user_id
                        """)
                .param("fullName", fullName).param("email", email).param("hash", passwordHash)
                .param("role", role.name()).query(Long.class).single();
    }

    @Override
    public void changeRole(long userId, Role role) {
        jdbc.sql("UPDATE user_account SET role_id = (SELECT role_id FROM role WHERE role_name = :role) WHERE user_id = :id")
                .param("role", role.name()).param("id", userId).update();
    }

    @Override
    public void setActive(long userId, boolean active) {
        jdbc.sql("UPDATE user_account SET user_active = :active WHERE user_id = :id")
                .param("active", active).param("id", userId).update();
    }

    @Override
    public void linkToCustomer(long userId, long customerId) {
        jdbc.sql("""
                        INSERT INTO requester (user_id, customer_id) VALUES (:userId, :customerId)
                        ON CONFLICT (user_id) DO UPDATE SET customer_id = EXCLUDED.customer_id
                        """)
                .param("userId", userId).param("customerId", customerId).update();
    }

    @Override
    public boolean hasRequester(long userId) {
        return jdbc.sql("SELECT EXISTS(SELECT 1 FROM requester WHERE user_id = :id)")
                .param("id", userId).query(Boolean.class).single();
    }

    @Override
    public void saveTechnicianProfile(long userId, int supportLevel, int maxCapacity) {
        jdbc.sql("""
                        INSERT INTO technician (user_id, technician_support_level, technician_max_capacity,
                                                technician_available)
                        VALUES (:id, :level, :capacity, TRUE)
                        ON CONFLICT (user_id) DO UPDATE
                        SET technician_support_level = EXCLUDED.technician_support_level,
                            technician_max_capacity = EXCLUDED.technician_max_capacity,
                            technician_available = TRUE
                        """)
                .param("id", userId).param("level", supportLevel).param("capacity", maxCapacity).update();
    }

    @Override
    public void markUnavailable(long userId) {
        jdbc.sql("UPDATE technician SET technician_available = FALSE WHERE user_id = :id")
                .param("id", userId).update();
    }

    @Override
    public boolean hasCurrentAssignments(long userId) {
        return jdbc.sql("""
                        SELECT EXISTS(SELECT 1 FROM ticket_assignment
                                      WHERE technician_id = :id AND ticket_assignment_ended_at IS NULL)
                        """)
                .param("id", userId).query(Boolean.class).single();
    }

    private static UserSummary toUser(ResultSet rs) throws SQLException {
        long customerId = rs.getLong("customer_id");
        Long customer = rs.wasNull() ? null : customerId;
        return new UserSummary(rs.getLong("user_id"), rs.getString("user_full_name"), rs.getString("user_email"),
                Role.valueOf(rs.getString("role_name")), rs.getBoolean("user_active"), customer,
                rs.getString("customer_name"),
                rs.getObject("user_created_at", OffsetDateTime.class).toInstant());
    }
}
