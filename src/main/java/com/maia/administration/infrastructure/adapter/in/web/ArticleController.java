package com.maia.administration.infrastructure.adapter.in.web;

import com.maia.administration.application.service.ManageArticlesService;
import com.maia.administration.domain.model.Article;
import com.maia.shared.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Base de conocimiento. Solo ADMIN (SecurityConfig). */
@RestController
@RequestMapping("/api/administration/articles")
class ArticleController {

    private final ManageArticlesService articles;

    ArticleController(ManageArticlesService articles) {
        this.articles = articles;
    }

    @GetMapping
    List<Article> findAll(@RequestParam(required = false) Long categoryId) {
        return articles.findAll(categoryId);
    }

    @GetMapping("/{id}")
    Article findById(@PathVariable long id) {
        return articles.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Article create(@Valid @RequestBody ArticleRequest request, Authentication authentication) {
        return articles.create(request.categoryId(), CurrentUser.from(authentication).id(), request.title(),
                request.content());
    }

    @PutMapping("/{id}")
    Article update(@PathVariable long id, @Valid @RequestBody ArticleRequest request) {
        return articles.update(id, request.categoryId(), request.title(), request.content());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deactivate(@PathVariable long id) {
        articles.deactivate(id);
    }

    record ArticleRequest(
            @NotNull(message = "La categoria es obligatoria") Long categoryId,
            @NotBlank(message = "El titulo es obligatorio")
            @Size(max = 150, message = "El titulo admite maximo 150 caracteres")
            @Pattern(regexp = "^[^\\x00]*$", message = "El titulo no puede contener caracteres nulos")
            String title,
            @NotBlank(message = "El contenido es obligatorio")
            @Size(min = 10, max = 20000, message = "El contenido debe tener entre 10 y 20000 caracteres")
            @Pattern(regexp = "^[^\\x00]*$", message = "El contenido no puede contener caracteres nulos")
            String content) {
    }
}
