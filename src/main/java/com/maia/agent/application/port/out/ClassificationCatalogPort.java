package com.maia.agent.application.port.out;

import com.maia.agent.domain.model.Category;
import com.maia.agent.domain.model.PriorityRange;
import java.util.List;
import java.util.Optional;

/** Catalogos que el triage necesita: categorias activas y rangos de prioridad. */
public interface ClassificationCatalogPort {

    List<Category> findActiveCategories();

    Optional<Category> findCategory(Long categoryId);

    List<PriorityRange> findPriorityRanges();
}
