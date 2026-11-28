package com.maia.agent.infrastructure.adapter.out.persistence;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface AgentDecisionJpaRepository extends JpaRepository<AgentDecisionEntity, Long> {

    List<AgentDecisionEntity> findByTicketIdOrderByCreatedAtAsc(Long ticketId);

    @Modifying
    @Query(value = """
            UPDATE agent_decision
               SET review_status     = :status,
                   reviewed_by       = :reviewerId,
                   reviewed_at       = :reviewedAt,
                   review_correction = CAST(:correction AS jsonb)
             WHERE id = :id
               AND review_status = 'PENDING'
            """, nativeQuery = true)
    int review(@Param("id") Long id,
               @Param("status") String status,
               @Param("reviewerId") Long reviewerId,
               @Param("reviewedAt") Instant reviewedAt,
               @Param("correction") String correction);
}
