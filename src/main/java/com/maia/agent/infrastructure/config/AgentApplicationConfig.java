package com.maia.agent.infrastructure.config;

import com.maia.agent.application.port.in.ReadAgentSettingsUseCase;
import com.maia.agent.application.port.out.AgentSettingsPort;
import com.maia.agent.application.port.out.LlmClientPort;
import com.maia.agent.application.port.out.RevisionPolicyPort;
import com.maia.agent.application.service.AgentSettingsService;
import com.maia.agent.infrastructure.adapter.out.llm.RestLlmClientAdapter;
import com.maia.agent.infrastructure.adapter.out.policy.ThresholdRevisionPolicyAdapter;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Ensambla el modulo del agente. La capa de aplicacion es Java puro (sin anotaciones de Spring):
 * aqui se decide que adaptador implementa cada puerto.
 */
@Configuration
public class AgentApplicationConfig {

    @Bean
    AgentSettingsService agentSettingsService(AgentSettingsPort settingsPort, AgentProperties properties) {
        return new AgentSettingsService(settingsPort, properties.settingDefaults());
    }

    @Bean
    RevisionPolicyPort revisionPolicy(ReadAgentSettingsUseCase settings) {
        return new ThresholdRevisionPolicyAdapter(settings);
    }

    /** Cliente real del servicio de IA; solo existe si hay URL configurada. Si no, aplica el stub. */
    @Bean
    @ConditionalOnExpression("!'${maia.agent.llm.base-url:}'.isBlank()")
    LlmClientPort restLlmClient(AgentProperties properties, RestClient.Builder builder) {
        AgentProperties.Llm llm = properties.llm();
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(llm.connectTimeoutMs()))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(llm.readTimeoutMs()));
        RestClient.Builder clientBuilder = builder.clone()
                .baseUrl(llm.baseUrl())
                .requestFactory(requestFactory);
        if (llm.apiKey() != null && !llm.apiKey().isBlank()) {
            // Autenticacion servicio a servicio con el modulo de IA
            clientBuilder.defaultHeader("X-Api-Key", llm.apiKey());
        }
        return new RestLlmClientAdapter(clientBuilder.build());
    }
}
