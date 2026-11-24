package com.maia.agent.application.service;

import com.maia.agent.application.port.out.UnitOfWorkPort.ConcurrentUpdateException;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Politica de reintento ante conflicto de concurrencia (version del ticket o bloqueo):
 * reintenta una sola vez y, si vuelve a chocar, omite el ticket hasta el siguiente ciclo.
 */
public final class ConflictRetry {

    private static final Logger log = LoggerFactory.getLogger(ConflictRetry.class);

    private ConflictRetry() {
    }

    /** Devuelve true si la operacion termino; false si se omitio por conflicto repetido. */
    public static boolean runWithSingleRetry(String operation, Long ticketId, Supplier<?> work) {
        try {
            work.get();
            return true;
        } catch (ConcurrentUpdateException first) {
            log.info("{} del ticket {}: conflicto de concurrencia, se reintenta una vez", operation, ticketId);
        }
        try {
            work.get();
            return true;
        } catch (ConcurrentUpdateException second) {
            log.warn("{} del ticket {}: conflicto repetido, se omite hasta el siguiente ciclo", operation, ticketId);
            return false;
        }
    }
}
