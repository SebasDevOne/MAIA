package com.maia.agent.infrastructure.adapter.out.llm;

import com.maia.agent.application.port.out.LlmClientPort;
import com.maia.agent.infrastructure.config.AgentProperties;

/**
 * Respaldo mientras no exista el servicio de IA: devuelve una clasificacion fija configurable.
 * Si no se configura la categoria, usa la primera categoria activa que llega en la solicitud.
 */
public class StubLlmClient implements LlmClientPort {

    private final AgentProperties.Stub config;

    public StubLlmClient(AgentProperties.Stub config) {
        this.config = config;
    }

    @Override
    public TriageResult classify(TriageRequest request) {
        Long categoryId = config.categoryId() != null
                ? config.categoryId()
                : request.categories().stream().findFirst().map(CategoryOption::id).orElse(null);
        return new TriageResult(categoryId, config.urgency(), config.impact(), config.confidence(),
                config.justification());
    }
}
