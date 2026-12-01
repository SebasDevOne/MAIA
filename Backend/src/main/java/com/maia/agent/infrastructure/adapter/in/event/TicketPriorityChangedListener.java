package com.maia.agent.infrastructure.adapter.in.event;

import com.maia.agent.application.port.in.RecalculateSlaUseCase;
import com.maia.agent.infrastructure.config.AgentAsyncConfig;
import com.maia.shared.event.TicketPriorityChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** HU-10: si otro modulo cambia la prioridad, el agente recalcula el SLA despues del commit. */
@Component
class TicketPriorityChangedListener {

    private static final Logger log = LoggerFactory.getLogger(TicketPriorityChangedListener.class);

    private final RecalculateSlaUseCase recalculateSla;

    TicketPriorityChangedListener(RecalculateSlaUseCase recalculateSla) {
        this.recalculateSla = recalculateSla;
    }

    @Async(AgentAsyncConfig.AGENT_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPriorityChanged(TicketPriorityChangedEvent event) {
        try {
            recalculateSla.recalculate(event.ticketId());
        } catch (RuntimeException ex) {
            log.error("Fallo el recalculo de SLA del ticket {}", event.ticketId(), ex);
        }
    }
}
