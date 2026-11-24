package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.TicketSlaPort;
import com.maia.agent.domain.model.SlaDeadlines;
import java.time.Instant;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class JpaTicketSlaAdapter implements TicketSlaPort {

    private final TicketSlaJpaRepository repository;

    JpaTicketSlaAdapter(TicketSlaJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void saveDeadlines(Long ticketId, SlaDeadlines deadlines) {
        repository.findById(ticketId).ifPresentOrElse(
                sla -> sla.reschedule(deadlines.responseDueAt(), deadlines.resolutionDueAt()),
                () -> repository.save(new TicketSlaEntity(ticketId, deadlines.responseDueAt(),
                        deadlines.resolutionDueAt())));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void markEvaluated(Long ticketId, Instant evaluatedAt, boolean clearRisk) {
        repository.findById(ticketId).ifPresent(sla -> sla.markEvaluated(evaluatedAt, clearRisk));
    }
}
