package com.maia.administration.infrastructure.adapter.out.persistence;

import com.maia.administration.application.port.out.ArchiveRepositoryPort;
import com.maia.administration.domain.model.ArchivedRecord;
import com.maia.administration.domain.model.ArchivedResource;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcArchiveRepositoryAdapter implements ArchiveRepositoryPort {

    private static final String TECHNICIAN_ROLE =
            "role_id = (SELECT role_id FROM role WHERE role_name = 'TECHNICIAN')";

    private final JdbcClient jdbc;

    JdbcArchiveRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ArchivedRecord> findInactive(ArchivedResource resource) {
        String sql = switch (resource) {
            case CATEGORIES -> "SELECT category_id, category_name FROM category WHERE NOT category_active ORDER BY 1";
            case CUSTOMER_TYPES -> "SELECT customer_type_id, customer_type_name FROM customer_type "
                    + "WHERE NOT customer_type_active ORDER BY 1";
            case CUSTOMERS -> "SELECT customer_id, customer_name FROM customer WHERE NOT customer_active ORDER BY 1";
            case TECHNICIANS -> "SELECT user_id, user_full_name FROM user_account WHERE NOT user_active AND "
                    + TECHNICIAN_ROLE + " ORDER BY 1";
            case ARTICLES -> "SELECT solution_article_id, solution_article_title FROM solution_article "
                    + "WHERE NOT solution_article_active ORDER BY 1";
        };
        return jdbc.sql(sql).query((rs, row) -> new ArchivedRecord(rs.getLong(1), rs.getString(2))).list();
    }

    @Override
    public Optional<String> blocker(ArchivedResource resource, long id) {
        return switch (resource) {
            case CUSTOMERS -> exists("""
                    SELECT 1 FROM customer c JOIN customer_type t ON t.customer_type_id = c.customer_type_id
                    WHERE c.customer_id = :id AND NOT t.customer_type_active
                    """, id, "Reactiva primero el tipo de cliente");
            case ARTICLES -> exists("""
                    SELECT 1 FROM solution_article a JOIN category c ON c.category_id = a.category_id
                    WHERE a.solution_article_id = :id AND NOT c.category_active
                    """, id, "Reactiva primero la categoria del articulo");
            case CATEGORIES, CUSTOMER_TYPES, TECHNICIANS -> Optional.empty();
        };
    }

    private Optional<String> exists(String query, long id, String reason) {
        boolean found = jdbc.sql("SELECT EXISTS(" + query + ")").param("id", id).query(Boolean.class).single();
        return found ? Optional.of(reason) : Optional.empty();
    }

    @Override
    public boolean activate(ArchivedResource resource, long id) {
        String sql = switch (resource) {
            case CATEGORIES -> "UPDATE category SET category_active = TRUE WHERE category_id = :id AND NOT category_active";
            case CUSTOMER_TYPES -> "UPDATE customer_type SET customer_type_active = TRUE "
                    + "WHERE customer_type_id = :id AND NOT customer_type_active";
            case CUSTOMERS -> "UPDATE customer SET customer_active = TRUE WHERE customer_id = :id AND NOT customer_active";
            case TECHNICIANS -> "UPDATE user_account SET user_active = TRUE WHERE user_id = :id AND NOT user_active AND "
                    + TECHNICIAN_ROLE;
            case ARTICLES -> "UPDATE solution_article SET solution_article_active = TRUE "
                    + "WHERE solution_article_id = :id AND NOT solution_article_active";
        };
        return jdbc.sql(sql).param("id", id).update() > 0;
    }
}
