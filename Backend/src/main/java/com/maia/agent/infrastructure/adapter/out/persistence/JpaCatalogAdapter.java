package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.ClassificationCatalogPort;
import com.maia.agent.application.port.out.SlaPolicyPort;
import com.maia.agent.domain.model.Category;
import com.maia.agent.domain.model.PriorityRange;
import com.maia.agent.domain.model.SlaPolicy;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Lectura de catalogos administrados por otros modulos (category, priority, sla_policy). Sin cache: cambian en caliente. */
@Component
class JpaCatalogAdapter implements ClassificationCatalogPort, SlaPolicyPort {

    private final CategoryJpaRepository categories;
    private final PriorityJpaRepository priorities;
    private final SlaPolicyJpaRepository slaPolicies;

    JpaCatalogAdapter(CategoryJpaRepository categories, PriorityJpaRepository priorities,
                      SlaPolicyJpaRepository slaPolicies) {
        this.categories = categories;
        this.priorities = priorities;
        this.slaPolicies = slaPolicies;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Category> findActiveCategories() {
        return categories.findByActiveTrueOrderByName().stream().map(JpaCatalogAdapter::toCategory).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Category> findCategory(Long categoryId) {
        return categories.findById(categoryId).map(JpaCatalogAdapter::toCategory);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PriorityRange> findPriorityRanges() {
        return priorities.findAllByOrderByMinScoreAsc().stream()
                .map(p -> new PriorityRange(p.getId(), p.getName(), p.getLevel(), p.getMinScore(), p.getMaxScore()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SlaPolicy> findByPriorityId(Long priorityId) {
        return slaPolicies.findByPriorityId(priorityId)
                .map(p -> new SlaPolicy(p.getPriorityId(), p.getResponseMinutes(), p.getResolutionMinutes(),
                        p.getEscalationThresholdPct(), p.getMaxAutoReassignments()));
    }

    private static Category toCategory(CategoryEntity entity) {
        return new Category(entity.getId(), entity.getName(), entity.getMinSupportLevel());
    }
}
