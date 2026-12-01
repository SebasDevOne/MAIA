package com.maia.ticket.infrastructure.adapter.in.web;

import com.maia.shared.security.session.SessionStore;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.maia.shared.config.ClockConfig;
import com.maia.shared.security.JwtProperties;
import com.maia.shared.security.SecurityConfig;
import com.maia.shared.web.GlobalExceptionHandler;
import com.maia.ticket.application.TicketCreationService;
import com.maia.ticket.application.TicketCreationService.CreatedTicket;
import com.maia.ticket.application.exception.InactiveRequesterException;
import java.util.Map;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(controllers = TicketController.class)
@Import({SecurityConfig.class, ClockConfig.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties(JwtProperties.class)
@ActiveProfiles("test")
class TicketControllerTest {

    @MockitoBean
    private SessionStore sessionStore;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @MockitoBean
    private TicketCreationService tickets;
    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void createsForAuthenticatedCustomerAndTrimsFields() throws Exception {
        given(tickets.create(42L, "Titulo", "Descripcion valida"))
                .willReturn(new CreatedTicket(5L, "TCK-000005", "NEW", "Titulo", "Descripcion valida"));
        mvc.perform(request("  Titulo  ", " Descripcion valida ").with(customer("42")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.status").value("NEW"));
        verify(tickets).create(42L, "Titulo", "Descripcion valida");
    }

    @Test
    void validatesBothFieldsAndTheirBoundaries() throws Exception {
        mvc.perform(request("  abc  ", "123456789").with(customer("42")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").isArray())
                .andExpect(jsonPath("$.errors.description").isArray());
        mvc.perform(request("a".repeat(121), "a".repeat(5001)).with(customer("42")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").isArray())
                .andExpect(jsonPath("$.errors.description").isArray());
        mvc.perform(post("/api/tickets").contentType(MediaType.APPLICATION_JSON).content("{}").with(customer("42")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").isArray())
                .andExpect(jsonPath("$.errors.description").isArray());
        verifyNoInteractions(tickets);
    }

    @Test
    void acceptsMinimumAndMaximumLengths() throws Exception {
        given(tickets.create(anyLong(), anyString(), anyString()))
                .willReturn(new CreatedTicket(5L, "TCK-000005", "NEW", "title", "description"));
        mvc.perform(request("a".repeat(5), "b".repeat(10)).with(customer("42")))
                .andExpect(status().isCreated());
        mvc.perform(request("a".repeat(120), "b".repeat(5000)).with(customer("42")))
                .andExpect(status().isCreated());
    }

    @Test
    void countsSupplementaryCharactersLikePostgresAndRejectsNullCharacters() throws Exception {
        String emoji = "\uD83D\uDE00";
        given(tickets.create(anyLong(), anyString(), anyString()))
                .willReturn(new CreatedTicket(5L, "TCK-000005", "NEW", "title", "description"));
        mvc.perform(request(emoji.repeat(120), emoji.repeat(10)).with(customer("42")))
                .andExpect(status().isCreated());
        mvc.perform(request(emoji.repeat(121), "Descripcion valida").with(customer("42")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").isArray());
        mvc.perform(request("Titulo\u0000", "Descripcion valida").with(customer("42")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").isArray());
    }

    @Test
    void requiresCustomerAndValidSubject() throws Exception {
        mvc.perform(request("Titulo", "Descripcion valida")).andExpect(status().isUnauthorized());
        mvc.perform(request("Titulo", "Descripcion valida")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isForbidden());
        mvc.perform(request("Titulo", "Descripcion valida").with(customer("incorrecto")))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(tickets);
    }

    @Test
    void rejectsCustomerWithoutActiveRequester() throws Exception {
        given(tickets.create(anyLong(), anyString(), anyString())).willThrow(new InactiveRequesterException());
        mvc.perform(request("Titulo", "Descripcion valida").with(customer("42")))
                .andExpect(status().isForbidden());
    }

    private MockHttpServletRequestBuilder request(String title, String description) throws Exception {
        return post("/api/tickets").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("title", title, "description", description)));
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor customer(String subject) {
        return jwt().jwt(token -> token.subject(subject)).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }
}
