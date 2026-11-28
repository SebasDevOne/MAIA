package com.maia.agent.infrastructure.adapter.out.persistence;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface TicketJpaRepository extends JpaRepository<TicketEntity, Long> {

    /** Tickets en NEW que toca triar: los que nunca fallaron y son viejos, o los que ya cumplieron su espera. */
    @Query("""
            SELECT t.id
              FROM TicketEntity t
              LEFT JOIN TicketTriageRetryEntity r ON r.ticketId = t.id
             WHERE t.statusId = :newStatusId
               AND t.active = true
               AND ((r.ticketId IS NULL AND t.createdAt < :createdBefore) OR r.nextAttemptAt <= :now)
             ORDER BY COALESCE(r.nextAttemptAt, t.createdAt)
            """)
    List<Long> findStaleNewTicketIds(@Param("newStatusId") Long newStatusId,
                                     @Param("createdBefore") Instant createdBefore,
                                     @Param("now") Instant now,
                                     Limit limit);
}
