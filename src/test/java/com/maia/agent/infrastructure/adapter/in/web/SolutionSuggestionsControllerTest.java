package com.maia.agent.infrastructure.adapter.in.web;

import com.maia.shared.security.session.SessionStore;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willDoNothing;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.maia.agent.application.exception.SuggestionNotFoundException;
import com.maia.agent.application.exception.TicketNotFoundException;
import com.maia.agent.application.port.in.SolutionSuggestionUseCase;
import com.maia.agent.application.port.in.SolutionSuggestionUseCase.SuggestionView;
import com.maia.shared.security.JwtProperties;
import com.maia.shared.security.SecurityConfig;
import java.math.BigDecimal;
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

@WebMvcTest(controllers = SolutionSuggestionsController.class)
@Import(SecurityConfig.class)
@EnableConfigurationProperties(JwtProperties.class)
@ActiveProfiles("test")
class SolutionSuggestionsControllerTest {

    @MockitoBean
    private SessionStore sessionStore;

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private SolutionSuggestionUseCase suggestions;
    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void adminCanGenerateSuggestions() throws Exception {
        given(suggestions.generateForTicket(1L)).willReturn(List.of(
                new SuggestionView(10L, 1L, 5L, null, "Reiniciar router",
                        "Paso 1: desconectar el cable...", new BigDecimal("0.8521"),
                        null, Instant.parse("2026-11-27T12:00:00Z"))));

        mvc.perform(post("/api/agent/suggestions/generate").param("ticketId", "1").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Reiniciar router"))
                .andExpect(jsonPath("$[0].score").value(0.8521));
    }

    @Test
    void adminCanReadSuggestions() throws Exception {
        given(suggestions.findByTicket(1L)).willReturn(List.of(
                new SuggestionView(10L, 1L, 5L, null, "Reiniciar router",
                        "Paso 1: desconectar...", new BigDecimal("0.8521"),
                        true, Instant.parse("2026-11-27T12:00:00Z"))));

        mvc.perform(get("/api/agent/suggestions").param("ticketId", "1").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].accepted").value(true));
    }

    @Test
    void adminCanRespondToSuggestion() throws Exception {
        willDoNothing().given(suggestions).respond(eq(10L), eq(true));

        mvc.perform(put("/api/agent/suggestions/10/respond")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accepted": true}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void respondWithoutAcceptedReturnsBadRequest() throws Exception {
        mvc.perform(put("/api/agent/suggestions/10/respond")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(suggestions);
    }

    @Test
    void generateWithUnknownTicketReturns404() throws Exception {
        given(suggestions.generateForTicket(999L)).willThrow(new TicketNotFoundException(999L));

        mvc.perform(post("/api/agent/suggestions/generate").param("ticketId", "999").with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").exists());
    }

    @Test
    void respondToUnknownSuggestionReturns404() throws Exception {
        willThrow(new SuggestionNotFoundException(99L)).given(suggestions).respond(eq(99L), eq(false));

        mvc.perform(put("/api/agent/suggestions/99/respond")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accepted": false}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").exists());
    }

    @Test
    void emptyListWhenNoSuggestions() throws Exception {
        given(suggestions.findByTicket(999L)).willReturn(List.of());

        mvc.perform(get("/api/agent/suggestions").param("ticketId", "999").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void nonAdminIsForbiddenAndAnonymousIsUnauthorized() throws Exception {
        mvc.perform(get("/api/agent/suggestions").param("ticketId", "1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TECHNICIAN"))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/agent/suggestions").param("ticketId", "1"))
                .andExpect(status().isUnauthorized());
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor admin() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}
