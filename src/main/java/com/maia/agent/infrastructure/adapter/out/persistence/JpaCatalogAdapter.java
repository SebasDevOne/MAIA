package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.ClassificationCatalogPort;
import com.maia.agent.application.port.out.SlaPolicyPort;
import com.maia.agent.domain.model.Category;
import com.maia.agent.domain.model.PriorityRange;
import com.maia.agent.domain.model.SlaPolicy;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Tuple;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Lectura de catalogos administrados por otros modulos (category, priority, sla_policy). Sin cache: cambian en caliente. */
@Component
class JpaCatalogAdapter implements ClassificationCatalogPort, SlaPolicyPort {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional(readOnly = true)
    public List<Category> findActiveCategories() {
        return rows("SELECT id, name, min_support_level FROM category WHERE active ORDER BY name")
                .stream().map(JpaCatalogAdapter::toCategory).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Category> findCategory(Long categoryId) {
        return entityManager.createNativeQuery(
                        "SELECT id, name, min_support_level FROM category WHERE id = :id", Tuple.class)
                .setParameter("id", categoryId)
                .getResultStream()
                .map(row -> toCategory((Tuple) row))
                .findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PriorityRange> findPriorityRanges() {
        return rows("SELECT id, name, level, min_score, max_score FROM priority ORDER BY min_score").stream()
                .map(row -> new PriorityRange(
                        ((Number) row.get("id")).longValue(),
                        row.get("name", String.class),
                        ((Number) row.get("level")).intValue(),
                        row.get("min_score", BigDecimal.class),
                        row.get("max_score", BigDecimal.class)))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SlaPolicy> findByPriorityId(Long priorityId) {
        return entityManager.createNativeQuery("""
                        SELECT priority_id, response_minutes, resolution_minutes,
                               escalation_threshold_pct, max_auto_reassignments
                        FROM sla_policy WHERE priority_id = :priorityId
                        """, Tuple.class)
                .setParameter("priorityId", priorityId)
                .getResultStream()
                .map(r -> {
                    Tuple row = (Tuple) r;
                    return new SlaPolicy(
                            ((Number) row.get("priority_id")).longValue(),
                            ((Number) row.get("response_minutes")).intValue(),
                            ((Number) row.get("resolution_minutes")).intValue(),
                            ((Number) row.get("escalation_threshold_pct")).intValue(),
                            ((Number) row.get("max_auto_reassignments")).intValue());
                })
                .findFirst();
    }

    @SuppressWarnings("unchecked")
    private List<Tuple> rows(String sql) {
        return entityManager.createNativeQuery(sql, Tuple.class).getResultList();
    }

    private static Category toCategory(Tuple row) {
        return new Category(((Number) row.get("id")).longValue(), row.get("name", String.class),
                ((Number) row.get("min_support_level")).intValue());
    }
}
