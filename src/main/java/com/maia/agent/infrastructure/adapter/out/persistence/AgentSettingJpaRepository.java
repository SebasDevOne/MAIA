package com.maia.agent.infrastructure.adapter.out.persistence;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface AgentSettingJpaRepository extends JpaRepository<AgentSettingEntity, String> {

    @Modifying
    @Query(value = """
            INSERT INTO agent_setting (setting_key, setting_value, description, updated_at)
            VALUES (:key, :value, :description, :now)
            ON CONFLICT (setting_key) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("key") String key, @Param("value") String value,
                       @Param("description") String description, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            INSERT INTO agent_setting (setting_key, setting_value, description, updated_at)
            VALUES (:key, :value, :description, :now)
            ON CONFLICT (setting_key) DO UPDATE
               SET setting_value = EXCLUDED.setting_value,
                   description   = EXCLUDED.description,
                   updated_at    = EXCLUDED.updated_at
            """, nativeQuery = true)
    int upsert(@Param("key") String key, @Param("value") String value,
               @Param("description") String description, @Param("now") Instant now);
}
