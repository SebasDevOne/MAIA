package com.maia.agent.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.maia.agent.application.port.out.LlmClientPort;
import com.maia.agent.infrastructure.adapter.out.llm.StubLlmClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

/** El stub solo aparece cuando nadie mas implementa el contrato. */
class AgentFallbackAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AgentFallbackAutoConfiguration.class))
            .withUserConfiguration(PropertiesConfig.class);

    @Test
    void stubIsRegisteredWhenThereIsNoRealAdapter() {
        runner.run(context -> assertThat(context).getBean(LlmClientPort.class).isInstanceOf(StubLlmClient.class));
    }

    @Test
    void realAdapterReplacesTheStubWithoutCodeChanges() {
        LlmClientPort real = request -> null;
        runner.withBean(LlmClientPort.class, () -> real)
                .run(context -> {
                    assertThat(context).hasSingleBean(LlmClientPort.class);
                    assertThat(context.getBean(LlmClientPort.class)).isSameAs(real);
                });
    }

    @Configuration
    @EnableConfigurationProperties(AgentProperties.class)
    static class PropertiesConfig {
    }
}
