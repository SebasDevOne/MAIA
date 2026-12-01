package com.maia.agent.infrastructure.adapter.out.llm;

import com.maia.agent.application.exception.LlmUnavailableException;
import com.maia.agent.application.port.out.LlmClientPort;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/**
 * Decorador que mide cada llamada al servicio de IA: latencia y resultado
 * (maia.agent.llm.calls con tag outcome = success | unavailable | invalid).
 */
public class MeteredLlmClient implements LlmClientPort {

    static final String CALLS_METRIC = "maia.agent.llm.calls";
    static final String CIRCUIT_STATE_METRIC = "maia.agent.llm.circuit.state";

    private final LlmClientPort delegate;
    private final MeterRegistry registry;

    public MeteredLlmClient(LlmClientPort delegate, MeterRegistry registry) {
        this.delegate = delegate;
        this.registry = registry;
    }

    @Override
    public TriageResult classify(TriageRequest request) {
        Timer.Sample sample = Timer.start(registry);
        String outcome = "success";
        try {
            return delegate.classify(request);
        } catch (LlmUnavailableException ex) {
            outcome = "unavailable";
            throw ex;
        } catch (RuntimeException ex) {
            outcome = "invalid";
            throw ex;
        } finally {
            sample.stop(Timer.builder(CALLS_METRIC)
                    .description("Llamadas al servicio de IA")
                    .tag("outcome", outcome)
                    .register(registry));
        }
    }

    /** Estado del circuito como numero: 0 cerrado, 1 abierto, 2 semiabierto, 3 otro. */
    public static void registerCircuitStateGauge(CircuitBreaker circuitBreaker, MeterRegistry registry) {
        Gauge.builder(CIRCUIT_STATE_METRIC, circuitBreaker, cb -> switch (cb.getState()) {
                    case CLOSED -> 0;
                    case OPEN, FORCED_OPEN -> 1;
                    case HALF_OPEN -> 2;
                    default -> 3;
                })
                .description("Estado del circuit breaker del servicio de IA (0 cerrado, 1 abierto, 2 semiabierto)")
                .register(registry);
    }
}
