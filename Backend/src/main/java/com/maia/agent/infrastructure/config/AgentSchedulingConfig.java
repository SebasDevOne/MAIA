package com.maia.agent.infrastructure.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Activa los barridos programados del agente. maia.agent.scheduling-enabled=false los apaga (p. ej. en pruebas). */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "maia.agent.scheduling-enabled", havingValue = "true", matchIfMissing = true)
public class AgentSchedulingConfig {
}
