package com.maia.agent.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface TicketStatusHistoryJpaRepository extends JpaRepository<TicketStatusHistoryEntity, Long> {
}
