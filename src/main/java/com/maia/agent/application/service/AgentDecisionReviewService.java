package com.maia.agent.application.service;

import com.maia.agent.application.exception.DecisionNotFoundException;
import com.maia.agent.application.exception.DecisionNotPendingException;
import com.maia.agent.application.exception.InvalidReviewException;
import com.maia.agent.application.port.in.ReadAgentDecisionsUseCase.AgentDecisionView;
import com.maia.agent.application.port.in.ReviewAgentDecisionUseCase;
import com.maia.agent.application.port.out.ClassificationCatalogPort;
import com.maia.agent.application.port.out.DecisionQueryPort;
import com.maia.agent.application.port.out.DecisionReviewPort;
import com.maia.agent.application.port.out.TicketPort;
import com.maia.agent.application.port.out.UnitOfWorkPort;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.Category;
import com.maia.agent.domain.model.ReviewStatus;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

/** HU-11: confirmar o corregir decisiones del agente marcadas para revision humana. */
public class AgentDecisionReviewService implements ReviewAgentDecisionUseCase {

    private final DecisionQueryPort queryPort;
    private final DecisionReviewPort reviewPort;
    private final TicketPort ticketPort;
    private final ClassificationCatalogPort catalog;
    private final SlaPlanner slaPlanner;
    private final UnitOfWorkPort unitOfWork;
    private final Clock clock;

    public AgentDecisionReviewService(DecisionQueryPort queryPort, DecisionReviewPort reviewPort,
                                      TicketPort ticketPort, ClassificationCatalogPort catalog,
                                      SlaPlanner slaPlanner, UnitOfWorkPort unitOfWork, Clock clock) {
        this.queryPort = queryPort;
        this.reviewPort = reviewPort;
        this.ticketPort = ticketPort;
        this.catalog = catalog;
        this.slaPlanner = slaPlanner;
        this.unitOfWork = unitOfWork;
        this.clock = clock;
    }

    @Override
    public void confirm(Long decisionId, Long reviewerId) {
        unitOfWork.inTransaction(() -> {
            AgentTicket ticket = lockTicketOf(decisionId);
            if (!ticket.isClassified()) {
                throw new InvalidReviewException(
                        "El ticket no tiene clasificacion que confirmar: usa CORRECTED con categoryId y priorityId");
            }
            markReviewed(decisionId, ReviewStatus.CONFIRMED, reviewerId, null);
            releaseIfNothingPending(ticket);
            ticketPort.save(ticket);
            return null;
        });
    }

    @Override
    public void correct(Long decisionId, Long reviewerId, Long categoryId, Long priorityId) {
        unitOfWork.inTransaction(() -> {
            AgentTicket ticket = lockTicketOf(decisionId);
            Category category = activeCategory(categoryId);
            requireExistingPriority(priorityId);
            if (priorityId == null && ticket.priorityId() == null) {
                throw new InvalidReviewException("El ticket no tiene prioridad: envia priorityId");
            }

            Map<String, Object> correction = new LinkedHashMap<>();
            correction.put("categoryId", categoryId);
            if (priorityId != null) {
                correction.put("priorityId", priorityId);
            }
            markReviewed(decisionId, ReviewStatus.CORRECTED, reviewerId, correction);

            boolean priorityChanged = priorityId != null && !priorityId.equals(ticket.priorityId());
            ticket.applyReviewCorrection(category, priorityId);
            releaseIfNothingPending(ticket);
            ticketPort.save(ticket);
            if (priorityChanged) {
                slaPlanner.plan(ticket);
            }
            return null;
        });
    }

    /** Bloquea el ticket: dos revisiones sobre el mismo ticket se atienden una despues de la otra. */
    private AgentTicket lockTicketOf(Long decisionId) {
        AgentDecisionView decision = queryPort.findById(decisionId)
                .orElseThrow(() -> new DecisionNotFoundException(decisionId));
        if (decision.reviewStatus() != ReviewStatus.PENDING) {
            throw new DecisionNotPendingException(decisionId);
        }
        return ticketPort.findByIdForUpdate(decision.ticketId())
                .orElseThrow(() -> new IllegalStateException("Ticket " + decision.ticketId() + " no encontrado"));
    }

    private void markReviewed(Long decisionId, ReviewStatus status, Long reviewerId, Map<String, Object> correction) {
        // False: otra persona la reviso mientras esperabamos el bloqueo. La excepcion revierte todo
        if (!reviewPort.markReviewed(decisionId, status, reviewerId, clock.instant(), correction)) {
            throw new DecisionNotPendingException(decisionId);
        }
    }

    private void releaseIfNothingPending(AgentTicket ticket) {
        if (!queryPort.hasPendingReview(ticket.id())) {
            ticket.clearReviewFlag();
        }
    }

    private Category activeCategory(Long categoryId) {
        return catalog.findActiveCategories().stream()
                .filter(c -> c.id().equals(categoryId))
                .findFirst()
                .orElseThrow(() -> new InvalidReviewException(
                        "La categoria " + categoryId + " no existe o esta inactiva"));
    }

    private void requireExistingPriority(Long priorityId) {
        if (priorityId != null && catalog.findPriorityRanges().stream().noneMatch(p -> p.id().equals(priorityId))) {
            throw new InvalidReviewException("La prioridad " + priorityId + " no existe");
        }
    }
}
