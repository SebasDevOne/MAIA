package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.domain.model.ReviewStatus;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface AgentDecisionJpaRepository extends JpaRepository<AgentDecisionEntity, Long> {

    List<AgentDecisionEntity> findByTicketIdOrderByCreatedAtAsc(Long ticketId);

    boolean existsByTicketIdAndReviewStatus(Long ticketId, ReviewStatus reviewStatus);

    /** Solo actualiza si sigue PENDING: devuelve 0 si otra persona ya la reviso. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE AgentDecisionEntity d
               SET d.reviewStatus = :status,
                   d.reviewedBy = :reviewerId,
                   d.reviewedAt = :reviewedAt,
                   d.reviewCorrection = :correction
             WHERE d.id = :id
               AND d.reviewStatus = com.maia.agent.domain.model.ReviewStatus.PENDING
            """)
    int review(@Param("id") Long id,
               @Param("status") ReviewStatus status,
               @Param("reviewerId") Long reviewerId,
               @Param("reviewedAt") Instant reviewedAt,
               @Param("correction") Map<String, Object> correction);
}
