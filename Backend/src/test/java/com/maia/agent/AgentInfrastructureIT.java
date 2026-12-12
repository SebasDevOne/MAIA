package com.maia.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.maia.agent.application.port.in.ReadAgentSettingsUseCase;
import com.maia.agent.application.port.out.AgentMetricsPort;
import com.maia.agent.application.port.out.DecisionLogPort;
import com.maia.agent.application.port.out.DecisionLogPort.AgentDecisionRecord;
import com.maia.agent.application.port.out.LlmClientPort;
import com.maia.agent.application.port.out.UnitOfWorkPort;
import com.maia.agent.domain.model.DecisionType;
import com.maia.agent.domain.model.ReviewStatus;
import com.maia.agent.infrastructure.adapter.out.llm.StubLlmClient;
import com.maia.agent.support.AbstractAgentIT;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Contratos y stubs: arranque con esquema validado, stub del LLM, bitacora y configuracion en caliente. */
class AgentInfrastructureIT extends AbstractAgentIT {

    @Autowired
    private LlmClientPort llmClient;
    @Autowired
    private DecisionLogPort decisionLog;
    @Autowired
    private UnitOfWorkPort unitOfWork;
    @Autowired
    private ReadAgentSettingsUseCase settings;
    @Autowired
    private MockMvc mvc;
    @Autowired
    private org.springframework.context.ApplicationContext applicationContext;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private AgentMetricsPort metrics;

    @Test
    void anotherLlmImplementationReplacesTheStubWithoutCodeChanges() {
        // El bean de prueba hace el papel del adaptador real de Tomas
        assertThat(llmClient).isSameAs(llm);
        assertThat(applicationContext.getBeansOfType(StubLlmClient.class)).isEmpty();
    }

    @Test
    void settingsAreSeededFromConfiguration() {
        assertThat(jdbc.queryForObject(
                "SELECT agent_setting_value FROM agent_setting WHERE agent_setting_key = 'CONFIDENCE_THRESHOLD'", String.class))
                .isEqualTo("0.90");
    }

    @Test
    void decisionIsPersistedWithJsonPayload() {
        long requester = data.requester(data.customer("ACME", "PREMIUM"));
        long ticketId = data.newTicket(requester, "Sin correo");

        Long decisionId = unitOfWork.inTransaction(() -> decisionLog.record(new AgentDecisionRecord(ticketId,
                DecisionType.TRIAGE, "Prueba", new BigDecimal("0.5"), ReviewStatus.PENDING,
                Map.of("urgency", 3, "factor", "1.25"))));

        assertThat(jdbc.queryForObject("SELECT agent_decision_payload->>'factor' FROM agent_decision WHERE agent_decision_id = ?",
                String.class, decisionId)).isEqualTo("1.25");
        assertThat(jdbc.queryForObject("SELECT agent_decision_review_status FROM agent_decision WHERE agent_decision_id = ?",
                String.class, decisionId)).isEqualTo("PENDING");
    }

    @Test
    void adminChangesSettingThroughTheApiAndItAppliesWithoutRestart() throws Exception {
        data.user("ADMIN", "admin@maia.local", "clave-segura");
        String token = login("admin@maia.local", "clave-segura");

        mvc.perform(put("/api/agent/settings/CONFIDENCE_THRESHOLD")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"value\":\"0.75\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value("0.75"));

        assertThat(settings.confidenceThreshold()).isEqualByComparingTo("0.75");
        mvc.perform(get("/api/agent/settings").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].value").value("0.75"));
    }

    @Test
    void technicianCannotChangeAgentSettings() throws Exception {
        data.user("TECHNICIAN", "tec@maia.local", "clave-segura");
        String token = login("tec@maia.local", "clave-segura");

        mvc.perform(get("/api/agent/settings").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void agentMetricsAreExposedOnlyToAdmins() throws Exception {
        metrics.triageFinished(AgentMetricsPort.TriageOutcome.RETRY_SCHEDULED);
        data.user("ADMIN", "admin@maia.local", "clave-segura");
        data.user("TECHNICIAN", "tec@maia.local", "clave-segura");

        mvc.perform(get("/actuator/metrics/maia.agent.triage")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/metrics/maia.agent.triage")
                        .header("Authorization", "Bearer " + login("tec@maia.local", "clave-segura")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/actuator/metrics/maia.agent.triage")
                        .header("Authorization", "Bearer " + login("admin@maia.local", "clave-segura")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableTags[?(@.tag == 'outcome')].values[*]", hasItem("retry_scheduled")));
        // El health sigue abierto para el balanceador
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    private String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("accessToken").asText();
    }
}
