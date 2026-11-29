package com.maia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.maia.agent.support.AbstractAgentIT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Usuarios y roles (HU-03), reactivacion de registros, formato unico de errores y CORS. */
class AccountsAndApiContractIT extends AbstractAgentIT {

    private static final String PASSWORD = "Contrasena1!x";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;

    private long admin;

    @BeforeEach
    void setUp() {
        admin = data.user("ADMIN", "admin@maia.local", "x");
    }

    @Test
    void anAdminManagesUsersAndARoleChangeClosesTheSessions() throws Exception {
        long customer = data.customer("Acme", "STANDARD");
        asAdmin(body(post("/api/administration/users"), user("ana@acme.com", "CUSTOMER", null)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.customerId").isArray());
        String created = asAdmin(body(post("/api/administration/users"), user("Ana@Acme.com", "CUSTOMER", customer)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("ana@acme.com"))
                .andExpect(jsonPath("$.customerName").value("Acme"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(created).get("id").asLong();
        asAdmin(body(post("/api/administration/users"), user("ana@acme.com", "SUPERVISOR", null)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errors.email").isArray());
        asAdmin(body(post("/api/administration/users"), user("t@acme.com", "TECHNICIAN", null)))
                .andExpect(status().isBadRequest());

        String token = login("ana@acme.com");
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token)).andExpect(status().isOk());

        asAdmin(body(put("/api/administration/users/" + id + "/role"),
                "{\"role\":\"TECHNICIAN\",\"supportLevel\":2,\"maxCapacity\":3}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("TECHNICIAN"));
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Debes iniciar sesion"));
        asAdmin(get("/api/administration/technicians/" + id)).andExpect(jsonPath("$.supportLevel").value(2));

        asAdmin(body(put("/api/administration/users/" + id + "/role"), "{\"role\":\"SUPERVISOR\"}"))
                .andExpect(status().isOk());
        asAdmin(get("/api/administration/technicians/" + id)).andExpect(status().isNotFound());
        asAdmin(get("/api/administration/users?role=SUPERVISOR&q=ana"))
                .andExpect(header().string("X-Total-Count", "1"));

        asAdmin(body(put("/api/administration/users/" + id + "/active"), "{\"active\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(body(post("/api/auth/login"), credentials("ana@acme.com")))
                .andExpect(status().isUnauthorized());
        asAdmin(body(put("/api/administration/users/" + admin + "/role"), "{\"role\":\"CUSTOMER\"}"))
                .andExpect(status().isConflict());
        asAdmin(body(put("/api/administration/users/" + admin + "/active"), "{\"active\":false}"))
                .andExpect(status().isConflict());
    }

    @Test
    void deactivatedRecordsCanBeReactivated() throws Exception {
        long category = data.category("Redes", 1);
        asAdmin(delete("/api/administration/categories/" + category)).andExpect(status().isNoContent());
        asAdmin(get("/api/administration/archived/categories"))
                .andExpect(jsonPath("$[0].id").value(category))
                .andExpect(jsonPath("$[0].name").value("Redes"));
        asAdmin(put("/api/administration/archived/categories/" + category + "/activate")).andExpect(status().isNoContent());
        asAdmin(get("/api/administration/categories/" + category)).andExpect(status().isOk());
        asAdmin(put("/api/administration/archived/categories/" + category + "/activate")).andExpect(status().isNotFound());
        for (String resource : new String[]{"customer-types", "customers", "technicians", "articles"}) {
            asAdmin(get("/api/administration/archived/" + resource)).andExpect(status().isOk());
        }
    }

    @Test
    void everyErrorUsesTheSameFormat() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized())
                .andExpect(header().exists("WWW-Authenticate"))
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(body(post("/api/auth/login"), "{\"email\":\"mal\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").isArray())
                .andExpect(jsonPath("$.errors.password").isArray());
        asAdmin(get("/api/agent/decisions")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Falta el parametro obligatorio: ticketId"));
        asAdmin(body(put("/api/agent/decisions/999/review"), "{\"action\":\"CONFIRMED\"}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.detail").exists());
        asAdmin(body(put("/api/agent/decisions/999/review"), "{no es json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La solicitud tiene un formato invalido"));
        asAdmin(get("/api/no-existe")).andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        asAdmin(delete("/api/me")).andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        asAdmin(get("/api/administration/categories/abc")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La solicitud tiene un formato invalido"));
    }

    @Test
    void onlyTheConfiguredOriginsCanCallTheApiFromABrowser() throws Exception {
        mvc.perform(options("/api/tickets/mine").header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
        mvc.perform(options("/api/tickets/mine").header("Origin", "http://otro.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
        String exposed = mvc.perform(get("/api/me").header("Origin", "http://localhost:4200"))
                .andReturn().getResponse().getHeader("Access-Control-Expose-Headers");
        assertThat(exposed).contains("X-Total-Count", "Retry-After");
    }

    private String user(String email, String role, Long customerId) {
        return "{\"fullName\":\"Ana\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\",\"role\":\""
                + role + "\",\"customerId\":" + customerId + "}";
    }

    private static String credentials(String email) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}";
    }

    private String login(String email) throws Exception {
        String response = mvc.perform(body(post("/api/auth/login"), credentials(email)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("accessToken").asText();
    }

    private static MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder request, String content) {
        return request.contentType(MediaType.APPLICATION_JSON).content(content);
    }

    private ResultActions asAdmin(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(jwt().jwt(j -> j.subject(String.valueOf(admin)))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }
}
