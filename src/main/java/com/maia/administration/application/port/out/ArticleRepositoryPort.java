package com.maia.administration.application.port.out;

import com.maia.administration.domain.model.Article;
import java.util.List;
import java.util.Optional;

public interface ArticleRepositoryPort {

    List<Article> findAll(boolean active, Long categoryId);

    Optional<Article> findActiveById(long id);

    long insert(long categoryId, long authorId, String title, String content);

    boolean update(long id, long categoryId, String title, String content);

    boolean deactivate(long id);
}
