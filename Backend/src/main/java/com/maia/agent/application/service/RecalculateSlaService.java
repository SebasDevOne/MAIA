package com.maia.agent.application.service;

import com.maia.agent.application.port.in.RecalculateSlaUseCase;
import com.maia.agent.application.port.out.TicketPort;
import com.maia.agent.application.port.out.UnitOfWorkPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Recalcula el SLA cuando otro modulo cambia la prioridad del ticket. */
public class RecalculateSlaService implements RecalculateSlaUseCase {

    private static final Logger log = LoggerFactory.getLogger(RecalculateSlaService.class);

    private final TicketPort tickets;
    private final SlaPlanner slaPlanner;
    private final UnitOfWorkPort unitOfWork;

    public RecalculateSlaService(TicketPort tickets, SlaPlanner slaPlanner, UnitOfWorkPort unitOfWork) {
        this.tickets = tickets;
        this.slaPlanner = slaPlanner;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public void recalculate(Long ticketId) {
        ConflictRetry.runWithSingleRetry("Recalculo de SLA", ticketId, () -> unitOfWork.inTransaction(() ->
                tickets.findById(ticketId)
                        .filter(ticket -> ticket.priorityId() != null)
                        .map(ticket -> {
                            slaPlanner.plan(ticket);
                            log.info("SLA del ticket {} recalculado por cambio de prioridad", ticketId);
                            return true;
                        })
                        .orElse(false)));
    }
}
