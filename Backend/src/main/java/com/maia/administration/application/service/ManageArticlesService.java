package com.maia.administration.application.service;

import com.maia.administration.application.exception.ResourceNotFoundException;
import com.maia.administration.application.port.out.ArticleRepositoryPort;
import com.maia.administration.application.port.out.CategoryRepositoryPort;
import com.maia.administration.domain.model.Article;
import java.util.List;

public class ManageArticlesService {

    private final ArticleRepositoryPort articles;
    private final CategoryRepositoryPort categories;

    public ManageArticlesService(ArticleRepositoryPort articles, CategoryRepositoryPort categories) {
        this.articles = articles;
        this.categories = categories;
    }

    public List<Article> findAll(Long categoryId) {
        return articles.findAll(true, categoryId);
    }

    public Article findById(long id) {
        return articles.findActiveById(id).orElseThrow(() -> notFound(id));
    }

    public Article create(long categoryId, long authorId, String title, String content) {
        requireCategory(categoryId);
        return findById(articles.insert(categoryId, authorId, title.strip(), content.strip()));
    }

    public Article update(long id, long categoryId, String title, String content) {
        findById(id);
        requireCategory(categoryId);
        if (!articles.update(id, categoryId, title.strip(), content.strip())) {
            throw notFound(id);
        }
        return findById(id);
    }

    public void deactivate(long id) {
        if (!articles.deactivate(id)) {
            throw notFound(id);
        }
    }

    private void requireCategory(long categoryId) {
        if (categories.findActiveById(categoryId).isEmpty()) {
            throw new ResourceNotFoundException("No se encontro una categoria activa con ID: " + categoryId);
        }
    }

    private static ResourceNotFoundException notFound(long id) {
        return new ResourceNotFoundException("No se encontro un articulo activo con ID: " + id);
    }
}
