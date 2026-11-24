package com.maia.agent.infrastructure.adapter.out.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.maia.agent.application.port.out.LlmClientPort.CategoryOption;
import com.maia.agent.application.port.out.LlmClientPort.LlmInvalidResponseException;
import com.maia.agent.application.port.out.LlmClientPort.LlmUnavailableException;
import com.maia.agent.application.port.out.LlmClientPort.TriageRequest;
import com.maia.agent.support.ProgrammableLlmClient;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import org.junit.jupiter.api.Test;

class MeteredLlmClientTest {

    private final TriageRequest request = new TriageRequest(1L, "t", "d", List.of(new CategoryOption(2L, "Redes")));
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final ProgrammableLlmClient delegate = new ProgrammableLlmClient();
    private final MeteredLlmClient client = new MeteredLlmClient(delegate, registry);

    @Test
    void everyCallIsTimedWithItsOutcome() {
        client.classify(request);
        delegate.fail("timeout");
        assertThatThrownBy(() -> client.classify(request)).isInstanceOf(LlmUnavailableException.class);
        delegate.failWithInvalidResponse("400");
        assertThatThrownBy(() -> client.classify(request)).isInstanceOf(LlmInvalidResponseException.class);

        assertThat(calls("success")).isEqualTo(1);
        assertThat(calls("unavailable")).isEqualTo(1);
        assertThat(calls("invalid")).isEqualTo(1);
    }

    @Test
    void circuitStateIsExposedAsGauge() {
        CircuitBreaker circuitBreaker = CircuitBreaker.ofDefaults("test");
        MeteredLlmClient.registerCircuitStateGauge(circuitBreaker, registry);
        assertThat(registry.get(MeteredLlmClient.CIRCUIT_STATE_METRIC).gauge().value()).isZero();

        circuitBreaker.transitionToOpenState();

        assertThat(registry.get(MeteredLlmClient.CIRCUIT_STATE_METRIC).gauge().value()).isEqualTo(1);
    }

    private long calls(String outcome) {
        return registry.get(MeteredLlmClient.CALLS_METRIC).tag("outcome", outcome).timer().count();
    }
}
