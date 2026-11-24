package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.AtRiskTicketPort;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Component
class JpaAtRiskTicketAdapter implements AtRiskTicketPort {

    /**
     * Ademas de "no final", el estado debe permitir al agente llegar a ASSIGNED o ESCALATED segun
     * ticket_status_transition (o ya estar en uno de ellos). Asi un ticket RESOLVED, que no es final pero
     * tampoco se reasigna, no entra al barrido. Usa el indice parcial ix_ticket_sla_at_risk.
     */
    private static final String CANDIDATES = """
            SELECT t.id
            FROM ticket_sla s
            JOIN ticket t ON t.id = s.ticket_id
            JOIN ticket_status st ON st.id = t.status_id
            WHERE s.at_risk
              AND t.active
              AND NOT t.requires_review
              AND NOT st.is_final
              AND (st.name IN ('ASSIGNED', 'ESCALATED')
                   OR EXISTS (SELECT 1
                              FROM ticket_status_transition tr
                              JOIN ticket_status target ON target.id = tr.to_status_id
                              WHERE tr.from_status_id = t.status_id
                                AND tr.actor = 'AGENT'
                                AND target.name IN ('ASSIGNED', 'ESCALATED')))
            ORDER BY s.resolution_due_at
            LIMIT :limit
            """;

    private final TicketSlaJpaRepository slaRepository;

    @PersistenceContext
    private EntityManager entityManager;

    JpaAtRiskTicketAdapter(TicketSlaJpaRepository slaRepository) {
        this.slaRepository = slaRepository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
    public List<Long> findCandidateIds(int limit) {
        @SuppressWarnings("unchecked")
        List<Number> ids = entityManager.createNativeQuery(CANDIDATES).setParameter("limit", limit).getResultList();
        return ids.stream().map(Number::longValue).toList();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<RiskSnapshot> findRisk(Long ticketId) {
        return slaRepository.findById(ticketId)
                .map(sla -> new RiskSnapshot(sla.getTicketId(), sla.getResolutionDueAt(), sla.isAtRisk()));
    }
}
