package com.maia.administration.infrastructure.adapter.out.persistence;

import com.maia.administration.application.port.out.CategoryRepositoryPort;
import com.maia.administration.domain.model.Category;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JdbcCategoryRepositoryAdapter implements CategoryRepositoryPort {

    private final JdbcTemplate jdbcTemplate;

    public JdbcCategoryRepositoryAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<Category> categoryRowMapper = (rs, rowNum) ->
            new Category(
                    rs.getLong("category_id"),
                    rs.getString("category_name"),
                    rs.getString("category_description"),
                    rs.getInt("category_min_support_level"),
                    rs.getBoolean("category_active")
            );

    @Override
    public List<Category> findAllActive() {
        String sql = """
                SELECT category_id, category_name, category_description, category_min_support_level, category_active
                FROM category
                WHERE category_active = TRUE
                ORDER BY category_id
                """;

        return jdbcTemplate.query(sql, categoryRowMapper);
    }

    @Override
    public Optional<Category> findActiveById(Long id) {
        String sql = """
                SELECT category_id, category_name, category_description, category_min_support_level, category_active
                FROM category
                WHERE category_id = ? AND category_active = TRUE
                """;

        return jdbcTemplate.query(sql, categoryRowMapper, id)
                .stream()
                .findFirst();
    }

    @Override
    public boolean existsByName(String name) {
        String sql = """
                SELECT EXISTS(
                    SELECT 1 FROM category
                    WHERE LOWER(category_name) = LOWER(?)
                )
                """;

        Boolean exists = jdbcTemplate.queryForObject(
                sql, Boolean.class, name
        );

        return Boolean.TRUE.equals(exists);
    }

    @Override
    public boolean existsByNameExceptId(String name, Long id) {
        String sql = """
                SELECT EXISTS(
                    SELECT 1 FROM category
                    WHERE LOWER(category_name) = LOWER(?)
                    AND category_id <> ?
                )
                """;

        Boolean exists = jdbcTemplate.queryForObject(
                sql, Boolean.class, name, id
        );

        return Boolean.TRUE.equals(exists);
    }

    @Override
    public Category insert(Category category) {
        String sql = """
                INSERT INTO category (
                    category_name, category_description, category_min_support_level, category_active
                )
                VALUES (?, ?, ?, TRUE)
                RETURNING category_id
                """;

        Long id = jdbcTemplate.queryForObject(
                sql,
                Long.class,
                category.name(),
                category.description(),
                category.minSupportLevel()
        );

        return new Category(
                id,
                category.name(),
                category.description(),
                category.minSupportLevel(),
                true
        );
    }

    @Override
    public boolean update(Category category) {
        String sql = """
                UPDATE category
                SET category_name = ?,
                    category_description = ?,
                    category_min_support_level = ?
                WHERE category_id = ? AND category_active = TRUE
                """;

        return jdbcTemplate.update(
                sql,
                category.name(),
                category.description(),
                category.minSupportLevel(),
                category.id()
        ) > 0;
    }

    @Override
    public boolean hasOpenTickets(Long id) {
        String sql = """
                SELECT EXISTS(
                    SELECT 1
                    FROM ticket t
                    JOIN ticket_status s ON s.ticket_status_id = t.status_id
                    WHERE t.ticket_active
                      AND NOT s.ticket_status_is_final
                      AND (t.category_id = ? OR t.tentative_category_id = ?)
                )
                """;

        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(sql, Boolean.class, id, id));
    }

    @Override
    public boolean deactivate(Long id) {
        String sql = """
                UPDATE category
                SET category_active = FALSE
                WHERE category_id = ? AND category_active = TRUE
                """;

        return jdbcTemplate.update(sql, id) > 0;
    }
}