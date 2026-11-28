package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.exception.ConcurrentUpdateException;
import com.maia.agent.application.port.out.UnitOfWorkPort;
import java.util.function.Supplier;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Una transaccion por llamada; traduce los conflictos de concurrencia a un error del puerto. */
@Component
class TransactionTemplateUnitOfWork implements UnitOfWorkPort {

    private final TransactionTemplate transactionTemplate;

    TransactionTemplateUnitOfWork(PlatformTransactionManager transactionManager) {
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setPropagationBehavior(TransactionTemplate.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public <T> T inTransaction(Supplier<T> work) {
        try {
            return transactionTemplate.execute(status -> work.get());
        } catch (OptimisticLockingFailureException | PessimisticLockingFailureException ex) {
            throw new ConcurrentUpdateException("Conflicto de concurrencia: " + ex.getMessage(), ex);
        }
    }
}
