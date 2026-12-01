package com.maia.agent.infrastructure.adapter.in.startup;

import com.maia.agent.application.port.in.ManageAgentSettingsUseCase;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Al arrancar, copia a agent_setting los valores del .env de las claves que aun no existen. */
@Component
class AgentSettingsInitializer implements ApplicationRunner {

    private final ManageAgentSettingsUseCase settings;

    AgentSettingsInitializer(ManageAgentSettingsUseCase settings) {
        this.settings = settings;
    }

    @Override
    public void run(ApplicationArguments args) {
        settings.initializeDefaults();
    }
}
