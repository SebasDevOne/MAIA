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
                    rs.getLong("id"),
                    rs.getString("name"),
                    rs.getString("description"),
                    rs.getInt("min_support_level"),
                    rs.getBoolean("active")
            );

    @Override
    public List<Category> findAllActive() {
        String sql = """
                SELECT id, name, description, min_support_level, active
                FROM category
                WHERE active = TRUE
                ORDER BY id
                """;

        return jdbcTemplate.query(sql, categoryRowMapper);
    }

    @Override
    public Optional<Category> findActiveById(Long id) {
        String sql = """
                SELECT id, name, description, min_support_level, active
                FROM category
                WHERE id = ? AND active = TRUE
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
                    WHERE LOWER(name) = LOWER(?)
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
                    WHERE LOWER(name) = LOWER(?)
                    AND id <> ?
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
                    name, description, min_support_level, active
                )
                VALUES (?, ?, ?, TRUE)
                RETURNING id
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
                SET name = ?,
                    description = ?,
                    min_support_level = ?
                WHERE id = ? AND active = TRUE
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
                    JOIN ticket_status s ON s.id = t.status_id
                    WHERE t.active
                      AND NOT s.is_final
                      AND (t.category_id = ? OR t.tentative_category_id = ?)
                )
                """;

        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(sql, Boolean.class, id, id));
    }

    @Override
    public boolean deactivate(Long id) {
        String sql = """
                UPDATE category
                SET active = FALSE
                WHERE id = ? AND active = TRUE
                """;

        return jdbcTemplate.update(sql, id) > 0;
    }
}