package com.maia.agent.infrastructure.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Pool propio del agente: las llamadas al LLM no compiten con los hilos de las peticiones HTTP.
 * Si la cola se llena, la tarea se descarta con log; el ticket sigue en NEW y lo retoma la recuperacion.
 */
@Configuration
@EnableAsync
public class AgentAsyncConfig {

    public static final String AGENT_EXECUTOR = "agentTaskExecutor";

    private static final Logger log = LoggerFactory.getLogger(AgentAsyncConfig.class);

    @Bean(name = AGENT_EXECUTOR)
    ThreadPoolTaskExecutor agentTaskExecutor(AgentProperties properties) {
        AgentProperties.Executor config = properties.executor();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("maia-agent-");
        executor.setCorePoolSize(config.corePoolSize());
        executor.setMaxPoolSize(Math.max(config.corePoolSize(), config.maxPoolSize()));
        executor.setQueueCapacity(config.queueCapacity());
        executor.setRejectedExecutionHandler((task, pool) ->
                log.warn("Cola del agente llena: tarea descartada; la recuperacion de triage la retomara"));
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        return executor;
    }
}
