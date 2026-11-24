package com.maia.agent.application.port.out;

import java.time.Instant;
import java.util.Optional;

/** Persistencia de la configuracion del agente (agent_setting). */
public interface AgentSettingsPort {

    Optional<AgentSettingEntry> find(String key);

    /** Inserta solo si la clave no existe. Devuelve true si inserto. */
    boolean insertIfAbsent(String key, String value, String description);

    AgentSettingEntry save(String key, String value, String description);

    record AgentSettingEntry(String key, String value, String description, Instant updatedAt) {
    }
}
