package com.maia.agent.infrastructure.adapter.out.persistence;

import org.springframework.data.domain.Limit;
import com.maia.agent.application.port.out.TicketPort;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.TicketStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mapea ticket <-> AgentTicket. save() copia los cambios sobre la entidad administrada de la misma
 * transaccion: Hibernate actualiza solo lo que cambio y valida ticket.version al confirmar.
 */
@Component
class JpaTicketAdapter implements TicketPort {

    private final TicketJpaRepository repository;
    private final TicketStatusCatalog statuses;
    private final Clock clock;

    JpaTicketAdapter(TicketJpaRepository repository, TicketStatusCatalog statuses, Clock clock) {
        this.repository = repository;
        this.statuses = statuses;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<AgentTicket> findById(Long ticketId) {
        return repository.findById(ticketId).map(this::toDomain);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<AgentTicket> findByIdForUpdate(Long ticketId) {
        return repository.lockById(ticketId).map(this::toDomain);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void save(AgentTicket ticket) {
        TicketEntity entity = repository.findById(ticket.id())
                .orElseThrow(() -> new IllegalStateException("El ticket " + ticket.id() + " no existe"));
        Long statusId = statuses.idOf(ticket.status());
        Short urgency = toShort(ticket.urgency());
        Short impact = toShort(ticket.impact());
        Short level = (short) ticket.requiredSupportLevel();
        Short reassignments = (short) ticket.autoReassignmentCount();
        boolean changed = !statusId.equals(entity.getStatusId())
                || !equal(ticket.categoryId(), entity.getCategoryId())
                || !equal(ticket.priorityId(), entity.getPriorityId())
                || !equal(urgency, entity.getUrgency())
                || !equal(impact, entity.getImpact())
                || !equalScore(ticket, entity)
                || !level.equals(entity.getRequiredSupportLevel())
                || !reassignments.equals(entity.getAutoReassignmentCount())
                || ticket.requiresReview() != entity.isRequiresReview();
        if (!changed) {
            return;
        }
        entity.setStatusId(statusId);
        entity.setCategoryId(ticket.categoryId());
        entity.setPriorityId(ticket.priorityId());
        entity.setUrgency(urgency);
        entity.setImpact(impact);
        entity.setPriorityScore(ticket.priorityScore());
        entity.setRequiredSupportLevel(level);
        entity.setAutoReassignmentCount(reassignments);
        entity.setRequiresReview(ticket.requiresReview());
        entity.setUpdatedAt(clock.instant());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> findStaleNewTicketIds(Instant createdBefore, Instant now, int limit) {
        return repository.findStaleNewTicketIds(statuses.idOf(TicketStatus.NEW), createdBefore, now,
                Limit.of(limit));
    }

    private AgentTicket toDomain(TicketEntity e) {
        return new AgentTicket(e.getId(), e.getTitle(), e.getDescription(), e.isActive(), e.getCreatedAt(),
                statuses.statusOf(e.getStatusId()), e.getCategoryId(), toInteger(e.getUrgency()),
                toInteger(e.getImpact()), e.getPriorityScore(), e.getPriorityId(), e.getRequiredSupportLevel(),
                e.getAutoReassignmentCount(), e.isRequiresReview());
    }

    private static boolean equalScore(AgentTicket ticket, TicketEntity entity) {
        if (ticket.priorityScore() == null || entity.getPriorityScore() == null) {
            return ticket.priorityScore() == entity.getPriorityScore();
        }
        return ticket.priorityScore().compareTo(entity.getPriorityScore()) == 0;
    }

    private static boolean equal(Object a, Object b) {
        return a == null ? b == null : a.equals(b);
    }

    private static Short toShort(Integer value) {
        return value == null ? null : value.shortValue();
    }

    private static Integer toInteger(Short value) {
        return value == null ? null : value.intValue();
    }
}
