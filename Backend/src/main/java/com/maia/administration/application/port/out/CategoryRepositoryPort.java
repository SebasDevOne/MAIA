
package com.maia.administration.application.port.out;

import com.maia.administration.domain.model.Category;
import java.util.List;
import java.util.Optional;

public interface CategoryRepositoryPort {

    List<Category> findAllActive();

    Optional<Category> findActiveById(Long id);

    boolean existsByName(String name);

    boolean existsByNameExceptId(String name, Long id);

    Category insert(Category category);

    boolean update(Category category);

    /** Hay tickets activos y no finales que usan la categoria (HU-07: no se desactiva una categoria en uso). */
    boolean hasOpenTickets(Long id);

    boolean deactivate(Long id);
}
