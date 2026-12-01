package com.maia.agent.support;

import com.maia.agent.application.port.in.ManageAgentSettingsUseCase;
import com.maia.agent.domain.setting.AgentSettingKey;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Base de las pruebas de integracion: Postgres 16 real con las migraciones de Flyway.
 * El contenedor se comparte entre clases (singleton) para no pagar el arranque en cada una.
 * Los schedulers se apagan: cada prueba dispara el barrido a mano y de forma deterministica.
 */
@SpringBootTest(properties = "maia.agent.scheduling-enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AbstractAgentIT.TestLlmConfig.class)
public abstract class AbstractAgentIT {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected TestData data;
    @Autowired
    protected ProgrammableLlmClient llm;
    @Autowired
    protected MutableClock clock;
    @Autowired
    private ManageAgentSettingsUseCase settings;
    @Autowired
    private ApplicationEventPublisher publisher;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void resetDatabase() {
        // Solo la prueba borra datos; el agente nunca lo hace
        jdbc.execute("""
                TRUNCATE ticket_triage_retry, ticket_status_history, ticket_assignment, agent_decision, ticket_sla, ticket_comment,
                         solution_suggestion, notification, ticket, technician_skill, technician, requester,
                         device, refresh_token, solution_article, user_account, customer, category
                RESTART IDENTITY CASCADE
                """);
        restoreCatalogs();
        String keys = String.join(",", Arrays.stream(AgentSettingKey.values()).map(k -> "'" + k.name() + "'").toList());
        jdbc.update("DELETE FROM agent_setting WHERE agent_setting_key IN (" + keys + ")");
        settings.initializeDefaults();
        llm.reset();
        clock.reset();
    }

    /** Las pruebas de administracion cambian estos catalogos: se devuelven a los valores de V2. */
    private void restoreCatalogs() {
        jdbc.update("DELETE FROM sla_policy");
        jdbc.update("""
                INSERT INTO sla_policy (priority_id, sla_policy_response_minutes, sla_policy_resolution_minutes)
                SELECT p.priority_id, v.response, v.resolution
                FROM (VALUES ('CRITICAL', 15, 240), ('HIGH', 60, 480), ('MEDIUM', 240, 1440), ('LOW', 480, 4320))
                     AS v(priority_name, response, resolution)
                JOIN priority p ON p.priority_name = v.priority_name
                """);
        jdbc.update("DELETE FROM customer_type WHERE customer_type_name NOT IN ('STANDARD', 'PREMIUM', 'CRITICAL')");
        jdbc.update("""
                UPDATE customer_type SET customer_type_active = TRUE, customer_type_priority_factor =
                    CASE customer_type_name WHEN 'PREMIUM' THEN 1.25 WHEN 'CRITICAL' THEN 1.50 ELSE 1.00 END
                """);
    }

    /** Publica el evento dentro de una transaccion, como lo hara el modulo de tickets (AFTER_COMMIT). */
    protected void publishInTransaction(Object event) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> publisher.publishEvent(event));
    }

    @TestConfiguration
    static class TestLlmConfig {

        @Bean
        ProgrammableLlmClient programmableLlmClient() {
            return new ProgrammableLlmClient();
        }

        /** Reemplaza al reloj del sistema en todo el contexto para poder adelantar el tiempo. */
        @Bean
        @Primary
        MutableClock mutableClock() {
            return new MutableClock();
        }
    }
}
