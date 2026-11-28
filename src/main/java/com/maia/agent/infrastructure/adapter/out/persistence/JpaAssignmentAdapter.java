package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.AssignmentPort;
import com.maia.agent.domain.model.AssignmentEndReason;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class JpaAssignmentAdapter implements AssignmentPort {

    private final TicketAssignmentJpaRepository repository;

    JpaAssignmentAdapter(TicketAssignmentJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<CurrentAssignment> findCurrent(Long ticketId) {
        return repository.findByTicketIdAndEndedAtIsNull(ticketId)
                .map(a -> new CurrentAssignment(a.getId(), a.getTechnicianId(), a.getAssignedAt()));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void create(Long ticketId, long technicianId, Long decisionId, Instant assignedAt) {
        Objects.requireNonNull(decisionId, "decisionId");
        // saveAndFlush: el indice unico de asignacion vigente falla aqui y no al confirmar
        repository.saveAndFlush(TicketAssignmentEntity.byAgent(ticketId, technicianId, decisionId, assignedAt));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void createManual(Long ticketId, long technicianId, long assignedBy, Instant assignedAt) {
        repository.saveAndFlush(TicketAssignmentEntity.byUser(ticketId, technicianId, assignedBy, assignedAt));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void close(Long assignmentId, Instant endedAt, AssignmentEndReason reason) {
        TicketAssignmentEntity assignment = repository.findById(assignmentId)
                .orElseThrow(() -> new IllegalStateException("La asignacion " + assignmentId + " no existe"));
        assignment.close(endedAt, reason);
        // Se cierra antes de crear la nueva: el indice unico solo admite una asignacion vigente por ticket
        repository.flush();
    }
}
