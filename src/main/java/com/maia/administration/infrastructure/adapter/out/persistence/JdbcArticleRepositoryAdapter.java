package com.maia.administration.infrastructure.adapter.out.persistence;

import com.maia.administration.application.port.out.ArticleRepositoryPort;
import com.maia.administration.domain.model.Article;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcArticleRepositoryAdapter implements ArticleRepositoryPort {

    private static final String SELECT = """
            SELECT a.solution_article_id, a.category_id, c.category_name, a.solution_article_title,
                   a.solution_article_content, a.solution_article_active, a.solution_article_created_at
            FROM solution_article a
            JOIN category c ON c.category_id = a.category_id
            """;

    private final JdbcClient jdbc;

    JdbcArticleRepositoryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Article> findAll(boolean active, Long categoryId) {
        return jdbc.sql(SELECT + """
                        WHERE a.solution_article_active = :active
                          AND (CAST(:categoryId AS bigint) IS NULL OR a.category_id = :categoryId)
                        ORDER BY a.solution_article_id
                        """)
                .param("active", active).param("categoryId", categoryId, java.sql.Types.BIGINT)
                .query((rs, row) -> toArticle(rs)).list();
    }

    @Override
    public Optional<Article> findActiveById(long id) {
        return jdbc.sql(SELECT + "WHERE a.solution_article_id = :id AND a.solution_article_active")
                .param("id", id).query((rs, row) -> toArticle(rs)).optional();
    }

    @Override
    public long insert(long categoryId, long authorId, String title, String content) {
        return jdbc.sql("""
                        INSERT INTO solution_article (category_id, created_by, solution_article_title,
                                                      solution_article_content)
                        VALUES (:categoryId, :authorId, :title, :content)
                        RETURNING solution_article_id
                        """)
                .param("categoryId", categoryId).param("authorId", authorId).param("title", title)
                .param("content", content).query(Long.class).single();
    }

    @Override
    public boolean update(long id, long categoryId, String title, String content) {
        return jdbc.sql("""
                        UPDATE solution_article
                        SET category_id = :categoryId, solution_article_title = :title,
                            solution_article_content = :content
                        WHERE solution_article_id = :id AND solution_article_active
                        """)
                .param("id", id).param("categoryId", categoryId).param("title", title).param("content", content)
                .update() > 0;
    }

    @Override
    public boolean deactivate(long id) {
        return jdbc.sql("""
                        UPDATE solution_article SET solution_article_active = FALSE
                        WHERE solution_article_id = :id AND solution_article_active
                        """)
                .param("id", id).update() > 0;
    }

    private static Article toArticle(ResultSet rs) throws SQLException {
        return new Article(rs.getLong("solution_article_id"), rs.getLong("category_id"),
                rs.getString("category_name"), rs.getString("solution_article_title"),
                rs.getString("solution_article_content"), rs.getBoolean("solution_article_active"),
                rs.getObject("solution_article_created_at", OffsetDateTime.class).toInstant());
    }
}
