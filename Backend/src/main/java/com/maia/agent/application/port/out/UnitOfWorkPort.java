package com.maia.agent.application.port.out;

import com.maia.agent.application.exception.ConcurrentUpdateException;
import java.util.function.Supplier;

/**
 * Ejecuta un bloque en una transaccion propia. Si hay conflicto de concurrencia (version del ticket,
 * bloqueo o deadlock) lanza {@link ConcurrentUpdateException} para que el caso de uso decida si reintenta.
 */
public interface UnitOfWorkPort {

    <T> T inTransaction(Supplier<T> work);
}
