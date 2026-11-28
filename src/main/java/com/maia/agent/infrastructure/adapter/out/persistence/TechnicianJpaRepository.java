package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface TechnicianJpaRepository extends JpaRepository<TechnicianEntity, Long> {

    /**
     * Elegibilidad HU-12 en una sola consulta: usuario activo, disponible, skill activo en la categoria y nivel
     * suficiente. La carga cuenta asignaciones vigentes (endedAt nulo) cuyo ticket no esta en estado final.
     */
    String ELIGIBLE = """
            SELECT new com.maia.agent.infrastructure.adapter.out.persistence.TechnicianLoadRow(
                       t.userId, t.supportLevel, s.skillLevel,
                       (SELECT count(a.id)
                          FROM TicketAssignmentEntity a
                          JOIN TicketEntity tk ON tk.id = a.ticketId
                          JOIN TicketStatusEntity st ON st.id = tk.statusId
                         WHERE a.technicianId = t.userId
                           AND a.endedAt IS NULL
                           AND st.finalStatus = false),
                       t.maxCapacity)
              FROM TechnicianEntity t
              JOIN UserAccountEntity u ON u.id = t.userId
              JOIN TechnicianSkillEntity s ON s.id.technicianId = t.userId
             WHERE s.id.categoryId = :categoryId
               AND s.active = true
               AND u.active = true
               AND t.available = true
               AND t.supportLevel >= :minLevel
            """;

    @Query(ELIGIBLE)
    List<TechnicianLoadRow> findEligible(@Param("categoryId") Long categoryId, @Param("minLevel") short minLevel);

    @Query(ELIGIBLE + " AND t.userId = :technicianId")
    Optional<TechnicianLoadRow> findEligibleById(@Param("technicianId") Long technicianId,
                                                 @Param("categoryId") Long categoryId,
                                                 @Param("minLevel") short minLevel);

    @Query("""
            SELECT new com.maia.agent.infrastructure.adapter.out.persistence.TechnicianWorkloadRow(
                       u.active, t.available,
                       (SELECT count(a.id)
                          FROM TicketAssignmentEntity a
                          JOIN TicketEntity tk ON tk.id = a.ticketId
                          JOIN TicketStatusEntity st ON st.id = tk.statusId
                         WHERE a.technicianId = t.userId
                           AND a.endedAt IS NULL
                           AND st.finalStatus = false),
                       t.maxCapacity)
              FROM TechnicianEntity t
              JOIN UserAccountEntity u ON u.id = t.userId
             WHERE t.userId = :technicianId
            """)
    Optional<TechnicianWorkloadRow> findWorkload(@Param("technicianId") Long technicianId);

    /** SELECT ... FOR UPDATE sobre la fila del tecnico. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TechnicianEntity t WHERE t.userId = :id")
    Optional<TechnicianEntity> lockById(@Param("id") Long id);
}
