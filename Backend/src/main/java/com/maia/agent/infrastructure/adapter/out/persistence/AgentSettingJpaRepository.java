package com.maia.agent.infrastructure.adapter.out.persistence;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface AgentSettingJpaRepository extends JpaRepository<AgentSettingEntity, String> {

    @Modifying
    @Query(value = """
            INSERT INTO agent_setting (agent_setting_key, agent_setting_value, agent_setting_description, agent_setting_updated_at)
            VALUES (:key, :value, :description, :now)
            ON CONFLICT (agent_setting_key) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("key") String key, @Param("value") String value,
                       @Param("description") String description, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            INSERT INTO agent_setting (agent_setting_key, agent_setting_value, agent_setting_description, agent_setting_updated_at)
            VALUES (:key, :value, :description, :now)
            ON CONFLICT (agent_setting_key) DO UPDATE
               SET agent_setting_value = EXCLUDED.agent_setting_value,
                   agent_setting_description   = EXCLUDED.agent_setting_description,
                   agent_setting_updated_at    = EXCLUDED.agent_setting_updated_at
            """, nativeQuery = true)
    int upsert(@Param("key") String key, @Param("value") String value,
               @Param("description") String description, @Param("now") Instant now);
}
