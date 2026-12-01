package com.maia.agent.support;

import com.maia.agent.application.port.out.UnitOfWorkPort;
import java.util.function.Supplier;

/** Unidad de trabajo de prueba: ejecuta directo, sin transaccion. */
public class DirectUnitOfWork implements UnitOfWorkPort {

    @Override
    public <T> T inTransaction(Supplier<T> work) {
        return work.get();
    }
}
