package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.AgentSettingsPort;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class JpaAgentSettingsAdapter implements AgentSettingsPort {

    private final AgentSettingJpaRepository repository;
    private final Clock clock;

    JpaAgentSettingsAdapter(AgentSettingJpaRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AgentSettingEntry> find(String key) {
        return repository.findById(key).map(JpaAgentSettingsAdapter::toEntry);
    }

    @Override
    @Transactional
    public boolean insertIfAbsent(String key, String value, String description) {
        return repository.insertIfAbsent(key, value, description, clock.instant()) > 0;
    }

    @Override
    @Transactional
    public AgentSettingEntry save(String key, String value, String description) {
        // Upsert atomico: dos administradores guardando a la vez no generan error de llave duplicada
        repository.upsert(key, value, description, clock.instant());
        return repository.findById(key).map(JpaAgentSettingsAdapter::toEntry).orElseThrow();
    }

    private static AgentSettingEntry toEntry(AgentSettingEntity entity) {
        return new AgentSettingEntry(entity.getKey(), entity.getValue(), entity.getDescription(), entity.getUpdatedAt());
    }
}
