package com.maia.agent.infrastructure.adapter.in.web;

import com.maia.shared.security.session.SessionStore;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.maia.agent.application.port.in.ReadAgentDecisionsUseCase;
import com.maia.agent.application.port.in.ReadAgentDecisionsUseCase.AgentDecisionView;
import com.maia.agent.domain.model.DecisionType;
import com.maia.agent.domain.model.ReviewStatus;
import com.maia.shared.security.JwtProperties;
import com.maia.shared.security.SecurityConfig;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = AgentDecisionsController.class)
@Import(SecurityConfig.class)
@EnableConfigurationProperties(JwtProperties.class)
@ActiveProfiles("test")
class AgentDecisionsControllerTest {

    @MockitoBean
    private SessionStore sessionStore;

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private ReadAgentDecisionsUseCase decisions;
    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void adminCanQueryDecisionsByTicket() throws Exception {
        given(decisions.findByTicket(1L)).willReturn(List.of(
                new AgentDecisionView(10L, 1L, DecisionType.TRIAGE, "Clasificado como Redes",
                        new BigDecimal("0.950"), ReviewStatus.NOT_REQUIRED,
                        Map.of("categoryId", 2), Instant.parse("2026-11-27T10:00:00Z")),
                new AgentDecisionView(11L, 1L, DecisionType.ASSIGNMENT, "Asignado a tecnico 5",
                        new BigDecimal("1.000"), ReviewStatus.NOT_REQUIRED,
                        Map.of("technicianId", 5), Instant.parse("2026-11-27T10:00:01Z"))));

        mvc.perform(get("/api/agent/decisions").param("ticketId", "1").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].type").value("TRIAGE"))
                .andExpect(jsonPath("$[0].justification").value("Clasificado como Redes"))
                .andExpect(jsonPath("$[1].type").value("ASSIGNMENT"));
    }

    @Test
    void emptyListWhenNoDecisions() throws Exception {
        given(decisions.findByTicket(999L)).willReturn(List.of());

        mvc.perform(get("/api/agent/decisions").param("ticketId", "999").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void nonAdminIsForbiddenAndAnonymousIsUnauthorized() throws Exception {
        mvc.perform(get("/api/agent/decisions").param("ticketId", "1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TECHNICIAN"))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/agent/decisions").param("ticketId", "1"))
                .andExpect(status().isUnauthorized());
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor admin() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}
