package com.maia.agent.application.service;

import com.maia.agent.application.port.in.ReadAgentSettingsUseCase;
import com.maia.agent.application.port.in.RecoverPendingTriageUseCase;
import com.maia.agent.application.port.in.TriageTicketUseCase;
import com.maia.agent.application.port.out.TicketPort;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Retoma tickets que llevan demasiado tiempo en NEW. Un ticket que falla no detiene a los demas. */
public class TriageRecoveryService implements RecoverPendingTriageUseCase {

    private static final Logger log = LoggerFactory.getLogger(TriageRecoveryService.class);

    private final TicketPort tickets;
    private final TriageTicketUseCase triage;
    private final ReadAgentSettingsUseCase settings;
    private final Clock clock;
    private final int batchSize;

    public TriageRecoveryService(TicketPort tickets, TriageTicketUseCase triage, ReadAgentSettingsUseCase settings,
                                 Clock clock, int batchSize) {
        this.tickets = tickets;
        this.triage = triage;
        this.settings = settings;
        this.clock = clock;
        this.batchSize = batchSize;
    }

    @Override
    public int recover() {
        Instant now = clock.instant();
        Instant createdBefore = now.minus(settings.triageRecoveryAge());
        List<Long> pending = tickets.findStaleNewTicketIds(createdBefore, now, batchSize);
        for (Long ticketId : pending) {
            try {
                triage.triage(ticketId);
            } catch (RuntimeException ex) {
                log.error("Fallo la recuperacion del triage del ticket {}; se reintenta en el siguiente ciclo",
                        ticketId, ex);
            }
        }
        if (!pending.isEmpty()) {
            log.info("Recuperacion de triage: {} ticket(s) en NEW procesados", pending.size());
        }
        return pending.size();
    }
}
