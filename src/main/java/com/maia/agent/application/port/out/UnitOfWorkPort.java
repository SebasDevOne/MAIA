package com.maia.agent.application.port.out;

import java.util.function.Supplier;

/**
 * Ejecuta un bloque en una transaccion propia. Si hay conflicto de concurrencia (version del ticket,
 * bloqueo o deadlock) lanza {@link ConcurrentUpdateException} para que el caso de uso decida si reintenta.
 */
public interface UnitOfWorkPort {

    <T> T inTransaction(Supplier<T> work);

    class ConcurrentUpdateException extends RuntimeException {

        public ConcurrentUpdateException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
