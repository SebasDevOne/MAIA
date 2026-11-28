package com.maia.agent.infrastructure.adapter.out.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface SlaPolicyJpaRepository extends JpaRepository<SlaPolicyEntity, Long> {

    Optional<SlaPolicyEntity> findByPriorityId(Long priorityId);
}
