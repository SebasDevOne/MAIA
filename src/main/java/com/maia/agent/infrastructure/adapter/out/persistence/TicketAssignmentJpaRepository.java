package com.maia.agent.infrastructure.adapter.out.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface TicketAssignmentJpaRepository extends JpaRepository<TicketAssignmentEntity, Long> {

    Optional<TicketAssignmentEntity> findByTicketIdAndEndedAtIsNull(Long ticketId);
}
