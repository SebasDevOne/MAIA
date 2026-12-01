package com.maia.agent.infrastructure.adapter.out.llm;

import com.maia.agent.application.exception.LlmUnavailableException;
import com.maia.agent.application.port.out.LlmClientPort;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;

/**
 * Decorador con circuit breaker sobre el cliente real. Si el servicio de IA falla seguido, el circuito se abre
 * y durante un rato las llamadas fallan de inmediato, sin esperar el timeout ni ocupar hilos del pool.
 * Solo cuenta como falla {@link LlmUnavailableException}: una respuesta invalida significa que el servicio
 * si esta arriba.
 */
public class CircuitBreakerLlmClient implements LlmClientPort {

    private final LlmClientPort delegate;
    private final CircuitBreaker circuitBreaker;

    public CircuitBreakerLlmClient(LlmClientPort delegate, CircuitBreaker circuitBreaker) {
        this.delegate = delegate;
        this.circuitBreaker = circuitBreaker;
    }

    @Override
    public TriageResult classify(TriageRequest request) {
        try {
            return circuitBreaker.executeSupplier(() -> delegate.classify(request));
        } catch (CallNotPermittedException ex) {
            throw new LlmUnavailableException("Circuito abierto: el servicio de IA fallo varias veces seguidas", ex);
        }
    }
}
