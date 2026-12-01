package com.maia.agent.infrastructure.adapter.out.llm;

import static org.assertj.core.api.Assertions.assertThat;

import com.maia.agent.application.port.out.LlmClientPort.CategoryOption;
import com.maia.agent.application.port.out.LlmClientPort.TriageRequest;
import com.maia.agent.application.port.out.LlmClientPort.TriageResult;
import com.maia.agent.infrastructure.config.AgentProperties;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class StubLlmClientTest {

    private final TriageRequest request = new TriageRequest(1L, "No imprime", "La impresora no responde",
            List.of(new CategoryOption(7L, "Hardware"), new CategoryOption(8L, "Redes")));

    @Test
    void returnsConfiguredFixedResult() {
        StubLlmClient stub = new StubLlmClient(new AgentProperties.Stub(8L, 4, 2, new BigDecimal("0.97"), "fijo"));

        TriageResult result = stub.classify(request);

        assertThat(result).isEqualTo(new TriageResult(8L, 4, 2, new BigDecimal("0.97"), "fijo"));
    }

    @Test
    void withoutConfiguredCategoryUsesFirstActiveCategory() {
        StubLlmClient stub = new StubLlmClient(new AgentProperties.Stub(null, 3, 3, new BigDecimal("0.95"), "fijo"));

        assertThat(stub.classify(request).categoryId()).isEqualTo(7L);
    }
}
