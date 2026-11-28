package com.maia.administration.application.service;

import com.maia.administration.application.exception.ConflictException;
import com.maia.administration.application.exception.ResourceNotFoundException;
import com.maia.administration.application.port.in.ManageCategoriesUseCase;
import com.maia.administration.application.port.out.CategoryRepositoryPort;
import com.maia.administration.domain.model.Category;

import java.util.List;

public class ManageCategoriesService implements ManageCategoriesUseCase {

    private final CategoryRepositoryPort categoryRepository;

    public ManageCategoriesService(CategoryRepositoryPort categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Override
    public List<Category> findAll() {
        return categoryRepository.findAllActive();
    }

    @Override
    public Category findById(Long id) {
        return categoryRepository.findActiveById(id)
                .orElseThrow(() -> new CategoryNotFoundException(id));
    }

    @Override
    public Category create(String name, String description, int minSupportLevel) {
        validateName(name);

        if (categoryRepository.existsByName(name.trim())) {
            throw new DuplicateCategoryNameException(name);
        }

        Category category = Category.create(name, description, minSupportLevel);
        return categoryRepository.insert(category);
    }

    @Override
    public Category update(
            Long id,
            String name,
            String description,
            int minSupportLevel
    ) {
        findById(id);
        validateName(name);

        if (categoryRepository.existsByNameExceptId(name.trim(), id)) {
            throw new DuplicateCategoryNameException(name);
        }

        Category updatedCategory = new Category(
                id,
                name,
                description,
                minSupportLevel,
                true
        );

        if (!categoryRepository.update(updatedCategory)) {
            throw new CategoryNotFoundException(id);
        }

        return updatedCategory;
    }

    @Override
    public void deactivate(Long id) {
        findById(id);

        if (categoryRepository.hasOpenTickets(id)) {
            throw new ConflictException(
                    "No se puede desactivar la categoría porque hay tickets abiertos que la usan.");
        }

        if (!categoryRepository.deactivate(id)) {
            throw new CategoryNotFoundException(id);
        }
    }

    private void validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("El nombre de la categoría es obligatorio.");
        }
    }

    public static class CategoryNotFoundException extends ResourceNotFoundException {
        public CategoryNotFoundException(Long id) {
            super("No se encontró una categoría activa con el ID: " + id);
        }
    }

    public static class DuplicateCategoryNameException extends ConflictException {
        public DuplicateCategoryNameException(String name) {
            super("Ya existe una categoría con el nombre: " + name);
        }
    }
}