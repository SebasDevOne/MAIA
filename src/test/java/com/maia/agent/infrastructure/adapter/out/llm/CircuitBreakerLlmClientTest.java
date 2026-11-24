package com.maia.agent.infrastructure.adapter.out.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.maia.agent.application.port.out.LlmClientPort.CategoryOption;
import com.maia.agent.application.port.out.LlmClientPort.LlmInvalidResponseException;
import com.maia.agent.application.port.out.LlmClientPort.LlmUnavailableException;
import com.maia.agent.application.port.out.LlmClientPort.TriageRequest;
import com.maia.agent.support.ProgrammableLlmClient;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CircuitBreakerLlmClientTest {

    private final TriageRequest request = new TriageRequest(1L, "t", "d", List.of(new CategoryOption(2L, "Redes")));
    private final ProgrammableLlmClient delegate = new ProgrammableLlmClient();

    private CircuitBreaker circuitBreaker;
    private CircuitBreakerLlmClient client;

    @BeforeEach
    void setUp() {
        circuitBreaker = CircuitBreaker.of("test", CircuitBreakerConfig.custom()
                .slidingWindowSize(4)
                .minimumNumberOfCalls(4)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofMinutes(1))
                .recordExceptions(LlmUnavailableException.class)
                .build());
        client = new CircuitBreakerLlmClient(delegate, circuitBreaker);
    }

    @Test
    void opensAfterRepeatedUnavailabilityAndThenFailsFastWithoutCallingTheService() {
        delegate.fail("timeout");
        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(() -> client.classify(request)).isInstanceOf(LlmUnavailableException.class);
        }
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        assertThatThrownBy(() -> client.classify(request)).isInstanceOf(LlmUnavailableException.class)
                .hasMessageContaining("Circuito abierto");
        assertThat(delegate.calls()).isEqualTo(4);
    }

    @Test
    void invalidResponsesDoNotOpenTheCircuit() {
        delegate.failWithInvalidResponse("400");
        for (int i = 0; i < 6; i++) {
            assertThatThrownBy(() -> client.classify(request)).isInstanceOf(LlmInvalidResponseException.class);
        }

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void successfulCallsPassThrough() {
        assertThat(client.classify(request).categoryId()).isEqualTo(2L);
    }
}
