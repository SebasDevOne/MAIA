package com.maia.agent.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface TicketStatusJpaRepository extends JpaRepository<TicketStatusEntity, Long> {
}
