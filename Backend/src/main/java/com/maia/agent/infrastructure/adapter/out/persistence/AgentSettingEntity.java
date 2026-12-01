package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "agent_setting")
class AgentSettingEntity {

    @Id
    @Column(name = "agent_setting_key", length = 60)
    private String key;

    @Column(name = "agent_setting_value", nullable = false, length = 250)
    private String value;

    @Column(name = "agent_setting_description", length = 250)
    private String description;

    @Column(name = "agent_setting_updated_at", nullable = false)
    private Instant updatedAt;

    protected AgentSettingEntity() {
    }

    String getKey() {
        return key;
    }

    String getValue() {
        return value;
    }

    String getDescription() {
        return description;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }
}
