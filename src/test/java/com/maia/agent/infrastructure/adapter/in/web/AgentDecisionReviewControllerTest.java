package com.maia.agent.infrastructure.adapter.in.web;

import com.maia.shared.security.session.SessionStore;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.willDoNothing;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.maia.agent.application.exception.DecisionNotFoundException;
import com.maia.agent.application.exception.DecisionNotPendingException;
import com.maia.agent.application.port.in.ReviewAgentDecisionUseCase;
import com.maia.shared.security.JwtProperties;
import com.maia.shared.security.SecurityConfig;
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

@WebMvcTest(controllers = AgentDecisionReviewController.class)
@Import(SecurityConfig.class)
@EnableConfigurationProperties(JwtProperties.class)
@ActiveProfiles("test")
class AgentDecisionReviewControllerTest {

    @MockitoBean
    private SessionStore sessionStore;

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private ReviewAgentDecisionUseCase reviewUseCase;
    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void adminCanConfirmDecision() throws Exception {
        willDoNothing().given(reviewUseCase).confirm(eq(10L), eq(1L));

        mvc.perform(put("/api/agent/decisions/10/review")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"action": "CONFIRMED"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void adminCanCorrectDecision() throws Exception {
        willDoNothing().given(reviewUseCase).correct(eq(10L), eq(1L), eq(3L), eq(2L));

        mvc.perform(put("/api/agent/decisions/10/review")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"action": "CORRECTED", "categoryId": 3, "priorityId": 2}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void correctWithoutCategoryIdReturnsBadRequest() throws Exception {
        mvc.perform(put("/api/agent/decisions/10/review")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"action": "CORRECTED"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("categoryId es obligatorio para CORRECTED"));
    }

    @Test
    void reviewWithoutActionReturnsBadRequest() throws Exception {
        mvc.perform(put("/api/agent/decisions/10/review")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void notFoundReturns404() throws Exception {
        willThrow(new DecisionNotFoundException(99L)).given(reviewUseCase).confirm(eq(99L), eq(1L));

        mvc.perform(put("/api/agent/decisions/99/review")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"action": "CONFIRMED"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").exists());
    }

    @Test
    void alreadyReviewedReturns409() throws Exception {
        willThrow(new DecisionNotPendingException(10L)).given(reviewUseCase).confirm(eq(10L), eq(1L));

        mvc.perform(put("/api/agent/decisions/10/review")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"action": "CONFIRMED"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").exists());
    }

    @Test
    void nonAdminIsForbiddenAndAnonymousIsUnauthorized() throws Exception {
        mvc.perform(put("/api/agent/decisions/10/review")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TECHNICIAN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"action": "CONFIRMED"}
                                """))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/agent/decisions/10/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"action": "CONFIRMED"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("1")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}
