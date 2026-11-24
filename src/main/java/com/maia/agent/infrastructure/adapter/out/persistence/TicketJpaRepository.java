package com.maia.agent.infrastructure.adapter.out.persistence;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface TicketJpaRepository extends JpaRepository<TicketEntity, Long> {

    @Query(value = """
            SELECT t.id FROM ticket t
            WHERE t.status_id = :newStatusId AND t.active AND t.created_at < :createdBefore
            ORDER BY t.created_at
            LIMIT :limit
            """, nativeQuery = true)
    List<Long> findStaleNewTicketIds(@Param("newStatusId") Long newStatusId,
                                     @Param("createdBefore") Instant createdBefore,
                                     @Param("limit") int limit);
}
