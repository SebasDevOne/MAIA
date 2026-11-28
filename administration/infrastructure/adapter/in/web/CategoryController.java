package com.maia.administration.infrastructure.adapter.in.web;

import com.maia.administration.application.port.in.ManageCategoriesUseCase;
import com.maia.administration.domain.model.Category;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/administration/categories")
public class CategoryController {

    private final ManageCategoriesUseCase manageCategoriesUseCase;

    public CategoryController(ManageCategoriesUseCase manageCategoriesUseCase) {
        this.manageCategoriesUseCase = manageCategoriesUseCase;
    }

    @GetMapping
    public ResponseEntity<List<Category>> findAll() {
        return ResponseEntity.ok(manageCategoriesUseCase.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Category> findById(@PathVariable Long id) {
        return ResponseEntity.ok(manageCategoriesUseCase.findById(id));
    }

    @PostMapping
    public ResponseEntity<Category> create(@Valid @RequestBody CategoryRequest request) {
        Category category = manageCategoriesUseCase.create(
                request.name(),
                request.description(),
                request.minSupportLevel()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(category);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Category> update(
            @PathVariable Long id,
            @Valid @RequestBody CategoryRequest request
    ) {
        Category category = manageCategoriesUseCase.update(
                id,
                request.name(),
                request.description(),
                request.minSupportLevel()
        );

        return ResponseEntity.ok(category);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deactivate(@PathVariable Long id) {
        manageCategoriesUseCase.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    public record CategoryRequest(
            @NotBlank(message = "El nombre es obligatorio")
            @Size(max = 80, message = "El nombre no puede superar 80 caracteres")
            @Pattern(regexp = "^[\\p{L}0-9][\\p{L}0-9 .,&/()_-]*$",
                    message = "El nombre solo admite letras, números, espacios y . , & / ( ) _ -")
            String name,
            @Size(max = 250, message = "La descripción no puede superar 250 caracteres")
            String description,
            @Min(value = 1, message = "El nivel de soporte mínimo es 1")
            @Max(value = 3, message = "El nivel de soporte máximo es 3")
            int minSupportLevel
    ) {}
}