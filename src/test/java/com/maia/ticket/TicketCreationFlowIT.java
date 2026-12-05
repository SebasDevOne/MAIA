package com.maia.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.maia.agent.application.port.in.TriageTicketUseCase;
import com.maia.agent.support.AbstractAgentIT;
import com.maia.shared.event.TicketCreatedEvent;
import com.maia.ticket.application.TicketCreationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/** HU-04: verifica la publicacion transaccional del evento y el rollback del ticket. */
@Import(TicketCreationFlowIT.TestEvents.class)
class TicketCreationFlowIT extends AbstractAgentIT {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private JwtDecoder decoder;
    @Autowired
    private TicketCreationService tickets;
    @Autowired
    private PlatformTransactionManager transactions;
    @Autowired
    private EventObserver observer;
    @MockitoBean
    private TriageTicketUseCase triage;

    @BeforeEach
    void resetObserver() {
        observer.reset();
    }

    @Test
    void customerCreatesNewTicketAndPublishesInsideTransaction() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Ana\",\"email\":\"ana@example.com\",\"password\":\"Contrasena1!\"}"))
                .andExpect(status().isCreated());
        String login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@example.com\",\"password\":\"Contrasena1!\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = json.readTree(login).get("accessToken").asText();
        Jwt decoded = decoder.decode(token);
        assertThat(decoded.getClaimAsStringList("roles")).containsExactly("CUSTOMER");

        String body = mvc.perform(post("/api/tickets").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Sin acceso\",\"description\":\"No puedo entrar al sistema\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("NEW"))
                .andReturn().getResponse().getContentAsString();
        JsonNode response = json.readTree(body);
        long ticketId = response.get("id").asLong();
        assertThat(data.status(ticketId)).isEqualTo("NEW");
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM ticket_status_history h
                JOIN ticket_status s ON s.id = h.new_status_id
                WHERE h.ticket_id = ? AND s.name = 'NEW' AND h.changed_by = ?
                """, Integer.class, ticketId, Long.parseLong(decoded.getSubject()))).isEqualTo(1);
        assertThat(observer.ticketId).isEqualTo(ticketId);
        assertThat(observer.inTransaction).isTrue();
        verify(triage, timeout(5000)).triage(ticketId);
    }

    @Test
    void rollbackDoesNotDispatchTriageOrPersistTicket() {
        long requester = data.requester(data.customer("Ana", "STANDARD"));
        assertThatThrownBy(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
            tickets.create(requester, "Sin acceso", "No puedo entrar al sistema");
            throw new IllegalStateException("rollback de prueba");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(observer.inTransaction).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ticket", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ticket_status_history", Integer.class)).isZero();
        verify(triage, never()).triage(observer.ticketId);
    }

    @TestConfiguration
    static class TestEvents {
        @Bean
        EventObserver eventObserver() {
            return new EventObserver();
        }
    }

    static class EventObserver {
        private Long ticketId;
        private boolean inTransaction;

        @EventListener
        void onCreated(TicketCreatedEvent event) {
            ticketId = event.ticketId();
            inTransaction = TransactionSynchronizationManager.isActualTransactionActive();
        }

        void reset() {
            ticketId = null;
            inTransaction = false;
        }
    }
}
