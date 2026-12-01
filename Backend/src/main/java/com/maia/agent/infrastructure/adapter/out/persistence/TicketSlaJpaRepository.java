package com.maia.agent.infrastructure.adapter.out.persistence;

import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface TicketSlaJpaRepository extends JpaRepository<TicketSlaEntity, Long> {

    /**
     * Ademas de "no final", el estado debe permitir al agente llegar a ASSIGNED o ESCALATED segun
     * ticket_status_transition (o ya estar en uno de ellos). Asi un ticket RESOLVED, que no es final pero
     * tampoco se reasigna, no entra al barrido.
     */
    @Query("""
            SELECT t.id
              FROM TicketSlaEntity s
              JOIN TicketEntity t ON t.id = s.ticketId
              JOIN TicketStatusEntity st ON st.id = t.statusId
             WHERE s.atRisk = true
               AND t.active = true
               AND t.requiresReview = false
               AND st.finalStatus = false
               AND (st.name IN ('ASSIGNED', 'ESCALATED')
                    OR EXISTS (SELECT 1
                                 FROM TicketStatusTransitionEntity tr
                                 JOIN TicketStatusEntity target ON target.id = tr.id.toStatusId
                                WHERE tr.id.fromStatusId = t.statusId
                                  AND tr.id.actor = 'AGENT'
                                  AND target.name IN ('ASSIGNED', 'ESCALATED')))
             ORDER BY s.resolutionDueAt
            """)
    List<Long> findAtRiskCandidateIds(Limit limit);
}
