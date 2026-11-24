package com.maia.agent.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.maia.agent.application.port.out.UnitOfWorkPort.ConcurrentUpdateException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ConflictRetryTest {

    @Test
    void retriesOnceAfterAConflict() {
        AtomicInteger attempts = new AtomicInteger();

        boolean done = ConflictRetry.runWithSingleRetry("op", 1L, () -> {
            if (attempts.incrementAndGet() == 1) {
                throw new ConcurrentUpdateException("version", null);
            }
            return true;
        });

        assertThat(done).isTrue();
        assertThat(attempts).hasValue(2);
    }

    @Test
    void skipsAfterSecondConflict() {
        AtomicInteger attempts = new AtomicInteger();

        boolean done = ConflictRetry.runWithSingleRetry("op", 1L, () -> {
            attempts.incrementAndGet();
            throw new ConcurrentUpdateException("version", null);
        });

        assertThat(done).isFalse();
        assertThat(attempts).hasValue(2);
    }
}
