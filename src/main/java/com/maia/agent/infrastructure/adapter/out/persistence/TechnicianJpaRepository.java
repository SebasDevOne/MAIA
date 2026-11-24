package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface TechnicianJpaRepository extends JpaRepository<TechnicianEntity, Long> {

    /** SELECT ... FOR UPDATE sobre la fila del tecnico. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TechnicianEntity t WHERE t.userId = :id")
    Optional<TechnicianEntity> lockById(@Param("id") Long id);
}
