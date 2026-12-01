package com.maia.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.maia.agent.support.AbstractAgentIT;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Inicio, renovacion y cierre de sesion contra Postgres real. */
class SessionFlowIT extends AbstractAgentIT {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;

    private long admin;

    @BeforeEach
    void createAdmin() {
        admin = data.user("ADMIN", "sesion@maia.local", "Secreta123");
    }

    @Test
    void refreshRotatesTheTokenAndStoresOnlyItsHash() throws Exception {
        JsonNode first = login();

        JsonNode second = body(refresh(first).andExpect(status().isOk()));

        assertThat(second.get("refreshToken").asText()).isNotEqualTo(first.get("refreshToken").asText());
        callApi(second).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_token WHERE refresh_token_hash = ?", Long.class,
                second.get("refreshToken").asText())).isZero();
    }

    @Test
    void reusingARefreshTokenClosesTheWholeSession() throws Exception {
        JsonNode first = login();
        JsonNode second = body(refresh(first));

        refresh(first).andExpect(status().isUnauthorized());

        refresh(second).andExpect(status().isUnauthorized());
        callApi(second).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutClosesOnlyThatSessionImmediately() throws Exception {
        JsonNode phone = login();
        JsonNode laptop = login();

        send("/api/auth/logout", phone).andExpect(status().isNoContent());
        send("/api/auth/logout", phone).andExpect(status().isNoContent());

        callApi(phone).andExpect(status().isUnauthorized());
        refresh(phone).andExpect(status().isUnauthorized());
        callApi(laptop).andExpect(status().isOk());
    }

    @Test
    void logoutAllClosesEverySession() throws Exception {
        JsonNode phone = login();
        JsonNode laptop = login();

        mvc.perform(post("/api/auth/logout-all").header("Authorization", bearer(phone)))
                .andExpect(status().isNoContent());

        callApi(laptop).andExpect(status().isUnauthorized());
        refresh(laptop).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/logout-all")).andExpect(status().isUnauthorized());
    }

    @Test
    void anExpiredRefreshTokenOrADeactivatedUserCannotRefresh() throws Exception {
        JsonNode expired = login();
        clock.advance(Duration.ofDays(8));
        refresh(expired).andExpect(status().isUnauthorized());
        clock.reset();

        JsonNode session = login();
        jdbc.update("UPDATE user_account SET user_active = FALSE WHERE user_id = ?", admin);
        refresh(session).andExpect(status().isUnauthorized());
    }

    @Test
    void simultaneousRefreshesNeverLeaveTwoValidTokens() throws Exception {
        JsonNode session = login();
        List<CompletableFuture<Integer>> calls = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            calls.add(CompletableFuture.supplyAsync(() -> {
                try {
                    return refresh(session).andReturn().getResponse().getStatus();
                } catch (Exception ex) {
                    throw new IllegalStateException(ex);
                }
            }));
        }

        List<Integer> statuses = calls.stream().map(CompletableFuture::join).toList();

        assertThat(statuses).containsOnlyOnce(200).containsOnly(200, 401);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_token WHERE refresh_token_revoked_at IS NULL", Long.class))
                .isZero();
    }

    private JsonNode login() throws Exception {
        return body(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"sesion@maia.local\",\"password\":\"Secreta123\"}"))
                .andExpect(status().isOk()));
    }

    private ResultActions refresh(JsonNode session) throws Exception {
        return send("/api/auth/refresh", session);
    }

    private ResultActions send(String path, JsonNode session) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + session.get("refreshToken").asText() + "\"}"));
    }

    private ResultActions callApi(JsonNode session) throws Exception {
        return mvc.perform(get("/api/agent/settings").header("Authorization", bearer(session)));
    }

    private static String bearer(JsonNode session) {
        return "Bearer " + session.get("accessToken").asText();
    }

    private JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
