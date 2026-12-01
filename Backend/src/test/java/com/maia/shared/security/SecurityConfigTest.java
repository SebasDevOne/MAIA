package com.maia.shared.security;

import com.maia.shared.security.session.SessionService;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.maia.shared.config.ClockConfig;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = AuthController.class)
@Import({SecurityConfig.class, JwtTokenService.class, ClockConfig.class, LoginThrottle.class,
        SessionService.class, InMemorySessionStore.class})
@EnableConfigurationProperties({JwtProperties.class, LoginThrottleProperties.class})
@ActiveProfiles("test")
class SecurityConfigTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    private UserDetailsService userDetailsService;
    @MockitoBean
    private UserAccounts userAccounts;

    @BeforeEach
    void setUp() {
        willThrow(new UsernameNotFoundException("no existe")).given(userDetailsService).loadUserByUsername(anyString());
        givenUser(1L, "admin@maia.local", "secreta", "ADMIN", true);
        givenUser(2L, "cliente@maia.local", "secreta", "CUSTOMER", true);
        givenUser(3L, "inactivo@maia.local", "secreta", "ADMIN", false);
        givenUser(4L, "victima@maia.local", "secreta", "CUSTOMER", true);
    }

    @Test
    void tooManyFailedLoginsBlockTheAccountEvenWithTheRightPassword() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(login("victima@maia.local", "intento-" + i)).andExpect(status().isUnauthorized());
        }

        mvc.perform(login("victima@maia.local", "secreta"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "900"));
    }

    @Test
    void loginWithValidCredentialsReturnsBearerToken() throws Exception {
        mvc.perform(login("admin@maia.local", "secreta"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void loginWithWrongPasswordOrUnknownUserOrInactiveUserReturns401() throws Exception {
        mvc.perform(login("admin@maia.local", "otra")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Credenciales invalidas"));
        mvc.perform(login("nadie@maia.local", "secreta")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Credenciales invalidas"));
        mvc.perform(login("inactivo@maia.local", "secreta")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Credenciales invalidas"));
    }

    @Test
    void loginWithInvalidPayloadReturns400() throws Exception {
        mvc.perform(login("no-es-correo", "")).andExpect(status().isBadRequest());
    }

    @Test
    void anyEndpointWithoutTokenIsRejected() throws Exception {
        mvc.perform(get("/api/tickets")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/agent/settings")).andExpect(status().isUnauthorized());
    }

    @Test
    void agentEndpointsRequireAdminRole() throws Exception {
        String customerToken = tokenFor("cliente@maia.local");
        String adminToken = tokenFor("admin@maia.local");

        mvc.perform(get("/api/agent/settings").header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        // Pasa la seguridad; el 404 solo indica que en este slice no hay controlador del agente
        mvc.perform(get("/api/agent/settings").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void tamperedTokenIsRejected() throws Exception {
        String token = tokenFor("cliente@maia.local");
        mvc.perform(get("/api/tickets").header("Authorization", "Bearer " + token + "x"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenStopsWorkingWhenTheUserIsDeactivatedOrChangesRole() throws Exception {
        String token = tokenFor("admin@maia.local");
        // 404: pasa la seguridad; en este slice no hay controlador del agente
        mvc.perform(get("/api/agent/settings").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        givenUser(1L, "admin@maia.local", "secreta", "ADMIN", false);
        mvc.perform(get("/api/agent/settings").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());

        givenUser(1L, "admin@maia.local", "secreta", "CUSTOMER", true);
        mvc.perform(get("/api/agent/settings").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    private String tokenFor(String email) throws Exception {
        String body = mvc.perform(login(email, "secreta")).andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(body);
        return json.get("accessToken").asText();
    }

    private org.springframework.test.web.servlet.RequestBuilder login(String email, String password) {
        return post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    private void givenUser(Long id, String email, String rawPassword, String role, boolean enabled) {
        String hash = passwordEncoder.encode(rawPassword);
        // Instancia nueva por llamada: Spring borra la clave del principal despues de autenticar
        willAnswer(inv -> new MaiaUserPrincipal(id, email, hash, enabled, role,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)))).given(userDetailsService).loadUserByUsername(email);
    }
}
