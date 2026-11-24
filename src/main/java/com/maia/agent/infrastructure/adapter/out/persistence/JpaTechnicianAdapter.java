package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.TechnicianPort;
import com.maia.agent.domain.model.TechnicianCandidate;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Tuple;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class JpaTechnicianAdapter implements TechnicianPort {

    /**
     * Elegibilidad HU-12 en una sola consulta: usuario activo, disponible, skill activo en la categoria y nivel
     * suficiente. La carga cuenta asignaciones vigentes (ended_at IS NULL) cuyo ticket no esta en estado final.
     */
    private static final String ELIGIBLE = """
            SELECT t.user_id AS technician_id, t.support_level, t.max_capacity, ts.skill_level,
                   (SELECT count(*)
                      FROM ticket_assignment a
                      JOIN ticket tk ON tk.id = a.ticket_id
                      JOIN ticket_status st ON st.id = tk.status_id
                     WHERE a.technician_id = t.user_id
                       AND a.ended_at IS NULL
                       AND NOT st.is_final) AS current_load
            FROM technician t
            JOIN app_user u ON u.id = t.user_id
            JOIN technician_skill ts ON ts.technician_id = t.user_id
                                    AND ts.category_id = :categoryId
                                    AND ts.active
            WHERE u.active
              AND t.available
              AND t.support_level >= :minLevel
            """;

    private final TechnicianJpaRepository repository;

    @PersistenceContext
    private EntityManager entityManager;

    JpaTechnicianAdapter(TechnicianJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<TechnicianCandidate> findEligible(Long categoryId, int minSupportLevel) {
        return query(ELIGIBLE, categoryId, minSupportLevel, null);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<TechnicianCandidate> lockAndReload(long technicianId, Long categoryId, int minSupportLevel) {
        if (repository.lockById(technicianId).isEmpty()) {
            return Optional.empty();
        }
        // Con la fila bloqueada, la carga leida ya incluye cualquier asignacion confirmada por otra transaccion
        return query(ELIGIBLE + " AND t.user_id = :technicianId", categoryId, minSupportLevel, technicianId)
                .stream().findFirst();
    }

    private List<TechnicianCandidate> query(String sql, Long categoryId, int minLevel, Long technicianId) {
        var query = entityManager.createNativeQuery(sql, Tuple.class)
                .setParameter("categoryId", categoryId)
                .setParameter("minLevel", minLevel);
        if (technicianId != null) {
            query.setParameter("technicianId", technicianId);
        }
        @SuppressWarnings("unchecked")
        List<Tuple> rows = query.getResultList();
        return rows.stream().map(row -> new TechnicianCandidate(
                        ((Number) row.get("technician_id")).longValue(),
                        ((Number) row.get("support_level")).intValue(),
                        ((Number) row.get("skill_level")).intValue(),
                        ((Number) row.get("current_load")).intValue(),
                        ((Number) row.get("max_capacity")).intValue()))
                .toList();
    }
}
