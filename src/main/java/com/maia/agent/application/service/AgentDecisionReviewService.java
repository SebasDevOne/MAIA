package com.maia.agent.application.service;

import com.maia.agent.application.exception.DecisionNotFoundException;
import com.maia.agent.application.exception.DecisionNotPendingException;
import com.maia.agent.application.port.in.ReadAgentDecisionsUseCase.AgentDecisionView;
import com.maia.agent.application.port.in.ReviewAgentDecisionUseCase;
import com.maia.agent.application.port.out.DecisionQueryPort;
import com.maia.agent.application.port.out.DecisionReviewPort;
import com.maia.agent.application.port.out.TicketPort;
import com.maia.agent.application.port.out.UnitOfWorkPort;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.ReviewStatus;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

/** HU-11: confirmar o corregir decisiones del agente marcadas para revision humana. */
public class AgentDecisionReviewService implements ReviewAgentDecisionUseCase {

    private final DecisionQueryPort queryPort;
    private final DecisionReviewPort reviewPort;
    private final TicketPort ticketPort;
    private final UnitOfWorkPort unitOfWork;
    private final Clock clock;

    public AgentDecisionReviewService(DecisionQueryPort queryPort, DecisionReviewPort reviewPort,
                                      TicketPort ticketPort, UnitOfWorkPort unitOfWork, Clock clock) {
        this.queryPort = queryPort;
        this.reviewPort = reviewPort;
        this.ticketPort = ticketPort;
        this.unitOfWork = unitOfWork;
        this.clock = clock;
    }

    @Override
    public void confirm(Long decisionId, Long reviewerId) {
        unitOfWork.inTransaction(() -> {
            AgentDecisionView decision = loadPendingDecision(decisionId);
            reviewPort.markReviewed(decisionId, ReviewStatus.CONFIRMED, reviewerId, clock.instant(), null);
            clearTicketReviewFlag(decision.ticketId());
            return null;
        });
    }

    @Override
    public void correct(Long decisionId, Long reviewerId, Long categoryId, Long priorityId) {
        unitOfWork.inTransaction(() -> {
            AgentDecisionView decision = loadPendingDecision(decisionId);
            Map<String, Object> correction = new LinkedHashMap<>();
            correction.put("categoryId", categoryId);
            if (priorityId != null) {
                correction.put("priorityId", priorityId);
            }
            reviewPort.markReviewed(decisionId, ReviewStatus.CORRECTED, reviewerId, clock.instant(), correction);
            AgentTicket ticket = ticketPort.findById(decision.ticketId())
                    .orElseThrow(() -> new IllegalStateException("Ticket " + decision.ticketId() + " no encontrado"));
            ticket.applyReviewCorrection(categoryId, priorityId);
            ticketPort.save(ticket);
            return null;
        });
    }

    private AgentDecisionView loadPendingDecision(Long decisionId) {
        AgentDecisionView decision = queryPort.findById(decisionId)
                .orElseThrow(() -> new DecisionNotFoundException(decisionId));
        if (decision.reviewStatus() != ReviewStatus.PENDING) {
            throw new DecisionNotPendingException(decisionId);
        }
        return decision;
    }

    private void clearTicketReviewFlag(Long ticketId) {
        AgentTicket ticket = ticketPort.findById(ticketId)
                .orElseThrow(() -> new IllegalStateException("Ticket " + ticketId + " no encontrado"));
        ticket.clearReviewFlag();
        ticketPort.save(ticket);
    }
}
