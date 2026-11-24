package com.maia.agent.infrastructure.adapter.out.persistence;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface TicketJpaRepository extends JpaRepository<TicketEntity, Long> {

    @Query(value = """
            SELECT t.id FROM ticket t
            LEFT JOIN ticket_triage_retry r ON r.ticket_id = t.id
            WHERE t.status_id = :newStatusId AND t.active
              AND ((r.ticket_id IS NULL AND t.created_at < :createdBefore) OR r.next_attempt_at <= :now)
            ORDER BY COALESCE(r.next_attempt_at, t.created_at)
            LIMIT :limit
            """, nativeQuery = true)
    List<Long> findStaleNewTicketIds(@Param("newStatusId") Long newStatusId,
                                     @Param("createdBefore") Instant createdBefore,
                                     @Param("now") Instant now,
                                     @Param("limit") int limit);
}
