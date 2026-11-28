package com.maia.agent.infrastructure.adapter.in.web;

import com.maia.shared.security.session.SessionStore;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.maia.agent.application.exception.UnknownAgentSettingException;
import com.maia.agent.application.port.in.ManageAgentSettingsUseCase;
import com.maia.agent.application.port.out.AgentSettingsPort.AgentSettingEntry;
import com.maia.agent.domain.exception.InvalidAgentSettingException;
import com.maia.shared.security.JwtProperties;
import com.maia.shared.security.SecurityConfig;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = AgentSettingsController.class)
@Import(SecurityConfig.class)
@EnableConfigurationProperties(JwtProperties.class)
@ActiveProfiles("test")
class AgentSettingsControllerTest {

    @MockitoBean
    private SessionStore sessionStore;

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private ManageAgentSettingsUseCase settings;
    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void adminCanListSettings() throws Exception {
        given(settings.list()).willReturn(List.of(
                new AgentSettingEntry("CONFIDENCE_THRESHOLD", "0.90", "umbral", Instant.EPOCH)));

        mvc.perform(get("/api/agent/settings").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].key").value("CONFIDENCE_THRESHOLD"))
                .andExpect(jsonPath("$[0].value").value("0.90"));
    }

    @Test
    void adminCanUpdateASetting() throws Exception {
        given(settings.update("CONFIDENCE_THRESHOLD", "0.8"))
                .willReturn(new AgentSettingEntry("CONFIDENCE_THRESHOLD", "0.8", "umbral", Instant.EPOCH));

        mvc.perform(put("/api/agent/settings/CONFIDENCE_THRESHOLD").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"value\":\"0.8\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value("0.8"));
    }

    @Test
    void invalidValueReturns400AndUnknownKeyReturns404() throws Exception {
        willThrow(new InvalidAgentSettingException("fuera de rango")).given(settings).update("CONFIDENCE_THRESHOLD", "9");
        willThrow(new UnknownAgentSettingException("OTRA")).given(settings).update("OTRA", "1");

        mvc.perform(put("/api/agent/settings/CONFIDENCE_THRESHOLD").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"value\":\"9\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/agent/settings/OTRA").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"value\":\"1\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/agent/settings/CONFIDENCE_THRESHOLD").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"value\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nonAdminIsForbiddenAndAnonymousIsUnauthorized() throws Exception {
        mvc.perform(get("/api/agent/settings")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TECHNICIAN"))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/agent/settings")).andExpect(status().isUnauthorized());
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor admin() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}
