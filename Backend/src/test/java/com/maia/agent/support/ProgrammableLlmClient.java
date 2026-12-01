package com.maia.agent.support;

import com.maia.agent.application.exception.LlmInvalidResponseException;
import com.maia.agent.application.exception.LlmUnavailableException;
import com.maia.agent.application.port.out.LlmClientPort;
import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * LLM de prueba que cada test programa a su gusto. Al registrarse como bean reemplaza al stub
 * (@ConditionalOnMissingBean), igual que lo hara el adaptador real.
 */
public class ProgrammableLlmClient implements LlmClientPort {

    private final AtomicInteger calls = new AtomicInteger();
    private volatile Function<TriageRequest, TriageResult> behavior;

    public ProgrammableLlmClient() {
        reset();
    }

    @Override
    public TriageResult classify(TriageRequest request) {
        calls.incrementAndGet();
        return behavior.apply(request);
    }

    public void reset() {
        calls.set(0);
        behavior = request -> new TriageResult(request.categories().getFirst().id(), 3, 3,
                new BigDecimal("0.95"), "Respuesta por defecto");
    }

    public void respond(Long categoryId, int urgency, int impact, String confidence) {
        behavior = request -> new TriageResult(categoryId, urgency, impact, new BigDecimal(confidence),
                "Clasificado por el LLM de prueba");
    }

    public void fail(String reason) {
        behavior = request -> {
            throw new LlmUnavailableException(reason);
        };
    }

    public void failWithInvalidResponse(String reason) {
        behavior = request -> {
            throw new LlmInvalidResponseException(reason);
        };
    }

    public int calls() {
        return calls.get();
    }
}
