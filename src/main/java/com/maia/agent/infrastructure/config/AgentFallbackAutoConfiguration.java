package com.maia.agent.infrastructure.config;

import com.maia.agent.application.port.out.LlmClientPort;
import com.maia.agent.infrastructure.adapter.out.llm.StubLlmClient;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * Stubs de los contratos con otros modulos. Es una auto-configuracion (registrada en
 * META-INF/spring/...AutoConfiguration.imports) para que se evalue DESPUES de los beans de la aplicacion:
 * asi @ConditionalOnMissingBean es confiable y el adaptador real reemplaza al stub sin tocar codigo.
 */
@AutoConfiguration
public class AgentFallbackAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(LlmClientPort.class)
    LlmClientPort stubLlmClient(AgentProperties properties) {
        LoggerFactory.getLogger(AgentFallbackAutoConfiguration.class)
                .warn("maia.agent.llm.base-url no configurado: el triage usa el stub del LLM");
        return new StubLlmClient(properties.llm().stub());
    }
}
