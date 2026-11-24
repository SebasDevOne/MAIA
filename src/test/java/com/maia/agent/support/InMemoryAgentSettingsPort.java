package com.maia.agent.support;

import com.maia.agent.application.port.out.AgentSettingsPort;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Doble de prueba en memoria para la configuracion del agente. */
public class InMemoryAgentSettingsPort implements AgentSettingsPort {

    private final Map<String, AgentSettingEntry> entries = new ConcurrentHashMap<>();

    @Override
    public Optional<AgentSettingEntry> find(String key) {
        return Optional.ofNullable(entries.get(key));
    }

    @Override
    public boolean insertIfAbsent(String key, String value, String description) {
        return entries.putIfAbsent(key, new AgentSettingEntry(key, value, description, Instant.now())) == null;
    }

    @Override
    public AgentSettingEntry save(String key, String value, String description) {
        AgentSettingEntry entry = new AgentSettingEntry(key, value, description, Instant.now());
        entries.put(key, entry);
        return entry;
    }

    public void putRaw(String key, String value) {
        entries.put(key, new AgentSettingEntry(key, value, null, Instant.now()));
    }
}
