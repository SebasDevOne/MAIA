package com.maia.agent.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface TicketStatusTransitionJpaRepository extends JpaRepository<TicketStatusTransitionEntity, TicketStatusTransitionId> {
}
