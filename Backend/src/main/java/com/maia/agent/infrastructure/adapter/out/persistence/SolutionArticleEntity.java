package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Articulo de la base de conocimiento (HU-13). */
@Entity
@Immutable
@Table(name = "solution_article")
class SolutionArticleEntity {

    @Id
    @Column(name = "solution_article_id")
    private Long id;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "solution_article_title")
    private String title;

    @Column(name = "solution_article_content", columnDefinition = "text")
    private String content;

    @Column(name = "solution_article_active")
    private boolean active;

    protected SolutionArticleEntity() {
    }

    Long getId() {
        return id;
    }

    Long getCategoryId() {
        return categoryId;
    }

    String getTitle() {
        return title;
    }

    String getContent() {
        return content;
    }

    boolean isActive() {
        return active;
    }
}
