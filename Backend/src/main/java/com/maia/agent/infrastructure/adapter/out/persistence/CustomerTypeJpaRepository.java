package com.maia.agent.infrastructure.adapter.out.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface CustomerTypeJpaRepository extends JpaRepository<CustomerTypeEntity, Long> {

    @Query("""
            SELECT new com.maia.agent.infrastructure.adapter.out.persistence.CustomerFactorRow(ct.name, ct.priorityFactor)
              FROM TicketEntity t
              JOIN RequesterEntity r ON r.userId = t.requesterId
              JOIN CustomerEntity c ON c.id = r.customerId
              LEFT JOIN CustomerTypeEntity ct ON ct.id = c.customerTypeId
             WHERE t.id = :ticketId
            """)
    Optional<CustomerFactorRow> findFactorByTicketId(@Param("ticketId") Long ticketId);
}
