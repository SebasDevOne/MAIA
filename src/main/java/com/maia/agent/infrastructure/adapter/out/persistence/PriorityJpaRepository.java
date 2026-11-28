package com.maia.agent.infrastructure.adapter.out.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface PriorityJpaRepository extends JpaRepository<PriorityEntity, Long> {

    List<PriorityEntity> findAllByOrderByMinScoreAsc();
}
