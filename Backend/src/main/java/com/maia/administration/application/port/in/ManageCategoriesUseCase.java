package com.maia.administration.application.port.in;

import com.maia.administration.domain.model.Category;
import java.util.List;

public interface ManageCategoriesUseCase {

    List<Category> findAll();

    Category findById(Long id);

    Category create(
            String name,
            String description,
            int minSupportLevel
    );

    Category update(
            Long id,
            String name,
            String description,
            int minSupportLevel
    );

    void deactivate(Long id);
}