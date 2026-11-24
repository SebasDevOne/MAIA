package com.maia.agent.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface TicketSlaJpaRepository extends JpaRepository<TicketSlaEntity, Long> {
}
