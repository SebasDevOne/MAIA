package com.maia.agent.infrastructure.adapter.in.event;

import com.maia.agent.application.port.in.TriageTicketUseCase;
import com.maia.agent.infrastructure.config.AgentAsyncConfig;
import com.maia.shared.event.TicketCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** HU-10: el triage arranca solo cuando la creacion del ticket ya se confirmo, en un hilo del agente. */
@Component
class TicketCreatedListener {

    private static final Logger log = LoggerFactory.getLogger(TicketCreatedListener.class);

    private final TriageTicketUseCase triage;

    TicketCreatedListener(TriageTicketUseCase triage) {
        this.triage = triage;
    }

    @Async(AgentAsyncConfig.AGENT_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTicketCreated(TicketCreatedEvent event) {
        try {
            triage.triage(event.ticketId());
        } catch (RuntimeException ex) {
            log.error("Fallo el triage del ticket {}; sigue en NEW y lo retomara la recuperacion",
                    event.ticketId(), ex);
        }
    }
}
