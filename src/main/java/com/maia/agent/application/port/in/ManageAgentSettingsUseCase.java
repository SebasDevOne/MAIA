package com.maia.agent.application.port.in;

import com.maia.agent.application.port.out.AgentSettingsPort.AgentSettingEntry;
import java.util.List;

/** Consulta y cambio de la configuracion del agente en caliente (endpoint de administracion). */
public interface ManageAgentSettingsUseCase {

    List<AgentSettingEntry> list();

    AgentSettingEntry update(String key, String value);

    /** Siembra los valores iniciales (.env) de las claves que aun no existen en la base. */
    void initializeDefaults();

    class UnknownAgentSettingException extends RuntimeException {

        public UnknownAgentSettingException(String key) {
            super("Clave de configuracion desconocida: " + key);
        }
    }
}
