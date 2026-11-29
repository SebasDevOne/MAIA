package com.maia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.maia.agent.support.AbstractAgentIT;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Atencion de tickets por personas: visibilidad por rol, estados, comentarios, prioridad, sugerencias y avisos. */
class TicketWorkflowIT extends AbstractAgentIT {

    @Autowired
    private MockMvc mvc;

    private long admin;
    private long supervisor;
    private long requester;
    private long technician;
    private long category;
    private long ticket;

    @BeforeEach
    void setUp() {
        admin = data.user("ADMIN", "admin@maia.local", "x");
        supervisor = data.user("SUPERVISOR", "super@maia.local", "x");
        requester = data.requester(data.customer("Acme", "STANDARD"));
        technician = data.technician(1, 5, true);
        category = data.category("Redes", 1);
        ticket = assignedTicket("Sin conexion wifi", technician);
    }

    @Test
    void eachRoleOnlySeesWhatItShould() throws Exception {
        long otherRequester = data.requester(data.customer("Otra", "STANDARD"));
        long otherTechnician = data.technician(1, 5, true);

        call(get("/api/tickets/" + ticket), requester, "CUSTOMER").andExpect(status().isOk())
                .andExpect(jsonPath("$.technician.id").value(technician))
                .andExpect(jsonPath("$.actions.statuses").isEmpty());
        call(get("/api/tickets/" + ticket), otherRequester, "CUSTOMER").andExpect(status().isNotFound());
        call(get("/api/tickets/" + ticket), technician, "TECHNICIAN").andExpect(status().isOk())
                .andExpect(jsonPath("$.actions.statuses[0]").value("IN_PROGRESS"));
        call(get("/api/tickets/" + ticket), otherTechnician, "TECHNICIAN").andExpect(status().isNotFound());
        call(get("/api/tickets/" + ticket), supervisor, "SUPERVISOR").andExpect(status().isOk())
                .andExpect(jsonPath("$.actions.canChangePriority").value(true));

        call(get("/api/tickets"), requester, "CUSTOMER").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").exists());
        call(get("/api/tickets"), technician, "TECHNICIAN").andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "1"))
                .andExpect(jsonPath("$[0].id").value(ticket));
        // Un tecnico no puede ampliar su alcance pidiendo los tickets de otro
        call(get("/api/tickets?technicianId=" + technician), otherTechnician, "TECHNICIAN")
                .andExpect(jsonPath("$").isEmpty());
        call(get("/api/tickets?q=wifi&status=assigned&priority=high&sort=due"), admin, "ADMIN")
                .andExpect(header().string("X-Total-Count", "1"));
        call(get("/api/tickets?q=%25"), admin, "ADMIN").andExpect(header().string("X-Total-Count", "0"));
        call(get("/api/tickets?unassigned=true"), admin, "ADMIN").andExpect(jsonPath("$").isEmpty());
        call(get("/api/tickets?sort=otro"), admin, "ADMIN").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.sort").isArray());
        call(get("/api/tickets/abc"), admin, "ADMIN").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La solicitud tiene un formato invalido"));
    }

    @Test
    void theTechnicianTakesTheTicketToClosedAndTheHistoryKeepsTheAuthor() throws Exception {
        changeStatus(technician, "TECHNICIAN", "{\"status\":\"RESOLVED\",\"solution\":\"Se reinicio el router\"}")
                .andExpect(status().isConflict());
        changeStatus(supervisor, "SUPERVISOR", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isForbidden());
        changeStatus(technician, "TECHNICIAN", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.sla.firstResponseAt").exists());
        changeStatus(technician, "TECHNICIAN", "{\"status\":\"RESOLVED\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.solution").isArray());
        changeStatus(technician, "TECHNICIAN", "{\"status\":\"RESOLVED\",\"solution\":\"Se reinicio el router\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solution").value("Se reinicio el router"))
                .andExpect(jsonPath("$.technician.id").value(technician))
                .andExpect(jsonPath("$.resolvedAt").exists());
        assertThat(openAssignments()).isZero();
        changeStatus(technician, "TECHNICIAN", "{\"status\":\"CLOSED\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.closedAt").exists());

        call(get("/api/tickets/" + ticket + "/history"), requester, "CUSTOMER").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[3].toStatus").value("CLOSED"))
                .andExpect(jsonPath("$[3].byAgent").value(false));
        comment(technician, "TECHNICIAN", "Tarde", false).andExpect(status().isConflict());
    }

    @Test
    void anAdminCanReopenAResolvedTicketAndItReturnsToItsTechnician() throws Exception {
        changeStatus(technician, "TECHNICIAN", "{\"status\":\"IN_PROGRESS\"}");
        changeStatus(technician, "TECHNICIAN", "{\"status\":\"RESOLVED\",\"solution\":\"Se reinicio el router\"}");
        changeStatus(admin, "ADMIN", "{\"status\":\"REOPENED\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.reason").isArray());
        changeStatus(admin, "ADMIN", "{\"status\":\"CLOSED\",\"reason\":\"x\"}").andExpect(status().isConflict());
        changeStatus(admin, "ADMIN", "{\"status\":\"REOPENED\",\"reason\":\"Sigue fallando\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REOPENED"))
                .andExpect(jsonPath("$.resolvedAt").isEmpty())
                .andExpect(jsonPath("$.technician.id").value(technician));
        assertThat(openAssignments()).isEqualTo(1);
    }

    @Test
    void anAdminReassignsATicketInProgress() throws Exception {
        long other = data.technician(1, 5, true);
        changeStatus(technician, "TECHNICIAN", "{\"status\":\"IN_PROGRESS\"}");
        call(json(post("/api/agent/tickets/" + ticket + "/assignment"), "{\"technicianId\":" + technician + "}"),
                admin, "ADMIN").andExpect(status().isConflict());
        call(json(post("/api/agent/tickets/" + ticket + "/assignment"), "{\"technicianId\":" + other + "}"),
                admin, "ADMIN").andExpect(status().isNoContent());

        assertThat(data.status(ticket)).isEqualTo("ASSIGNED");
        assertThat(openAssignments()).isEqualTo(1);
        call(get("/api/tickets/" + ticket), technician, "TECHNICIAN").andExpect(status().isNotFound());
        call(get("/api/tickets/" + ticket), other, "TECHNICIAN").andExpect(status().isOk());
    }

    @Test
    void internalCommentsAreHiddenFromTheRequester() throws Exception {
        comment(requester, "CUSTOMER", "Sigo sin internet", false).andExpect(status().isCreated());
        comment(requester, "CUSTOMER", "nota", true).andExpect(status().isForbidden());
        comment(technician, "TECHNICIAN", "Revisar el switch", true).andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorRole").value("TECHNICIAN"));
        comment(technician, "TECHNICIAN", "   ", false).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.content").isArray());

        call(get("/api/tickets/" + ticket + "/comments"), requester, "CUSTOMER")
                .andExpect(jsonPath("$.length()").value(1));
        call(get("/api/tickets/" + ticket + "/comments"), technician, "TECHNICIAN")
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void aSupervisorChangesThePriorityAndTheSlaIsRecalculated() throws Exception {
        long critical = priority("CRITICAL");
        String body = "{\"priorityId\":" + critical + ",\"reason\":\"Afecta a toda la sede\"}";
        call(json(put("/api/tickets/" + ticket + "/priority"), body), technician, "TECHNICIAN")
                .andExpect(status().isForbidden());
        call(json(put("/api/tickets/" + ticket + "/priority"), "{\"priorityId\":999}"), supervisor, "SUPERVISOR")
                .andExpect(status().isBadRequest());
        call(json(put("/api/tickets/" + ticket + "/priority"), body), supervisor, "SUPERVISOR")
                .andExpect(status().isOk()).andExpect(jsonPath("$.priority").value("CRITICAL"));

        // El agente recalcula en segundo plano: 240 minutos de resolucion para CRITICAL
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(jdbc.queryForObject("""
                SELECT round(extract(epoch FROM (s.ticket_sla_resolution_due_at - t.ticket_created_at)) / 60)
                FROM ticket_sla s JOIN ticket t ON t.ticket_id = s.ticket_id WHERE s.ticket_id = ?
                """, Integer.class, ticket)).isEqualTo(240));
    }

    @Test
    void theTechnicianGetsSuggestionsFromArticlesAndResolvedTickets() throws Exception {
        long previous = assignedTicket("Sin conexion wifi en la oficina", technician);
        call(json(put("/api/tickets/" + previous + "/status"), "{\"status\":\"IN_PROGRESS\"}"), technician,
                "TECHNICIAN");
        call(json(put("/api/tickets/" + previous + "/status"),
                "{\"status\":\"RESOLVED\",\"solution\":\"Cambiar el canal del access point\"}"), technician,
                "TECHNICIAN");
        call(json(post("/api/administration/articles"), "{\"categoryId\":" + category
                + ",\"title\":\"Conexion wifi\",\"content\":\"Reiniciar el equipo y revisar la conexion wifi\"}"),
                admin, "ADMIN").andExpect(status().isCreated()).andExpect(jsonPath("$.categoryName").value("Redes"));
        jdbc.update("UPDATE agent_setting SET agent_setting_value = '0' WHERE agent_setting_key = 'SIMILARITY_MIN_SCORE'");

        call(post("/api/tickets/" + ticket + "/suggestions"), technician, "TECHNICIAN").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.similarTicketId == " + previous + ")].snippet")
                        .value("Cambiar el canal del access point"));
        // Generar de nuevo no duplica
        call(post("/api/tickets/" + ticket + "/suggestions"), technician, "TECHNICIAN")
                .andExpect(jsonPath("$.length()").value(2));
        long suggestion = jdbc.queryForObject("SELECT min(solution_suggestion_id) FROM solution_suggestion", Long.class);
        call(json(put("/api/tickets/" + ticket + "/suggestions/" + suggestion), "{\"accepted\":true}"), technician,
                "TECHNICIAN").andExpect(status().isOk());
        call(json(put("/api/tickets/" + previous + "/suggestions/" + suggestion), "{\"accepted\":true}"), technician,
                "TECHNICIAN").andExpect(status().isNotFound());
        call(get("/api/tickets/" + ticket + "/suggestions"), requester, "CUSTOMER").andExpect(status().isForbidden());

        call(get("/api/reports/summary"), supervisor, "SUPERVISOR").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTickets").value(2))
                .andExpect(jsonPath("$.openTickets").value(1))
                .andExpect(jsonPath("$.suggestionsAccepted").value(1))
                .andExpect(jsonPath("$.byStatus.RESOLVED").value(1));
        call(get("/api/reports/technicians"), admin, "ADMIN")
                .andExpect(jsonPath("$[0].currentLoad").value(1));
        call(get("/api/reports/summary"), technician, "TECHNICIAN").andExpect(status().isForbidden());
    }

    @Test
    void assignmentsAndSlaRiskNotifyTheRightPeople() throws Exception {
        call(get("/api/notifications/unread-count"), technician, "TECHNICIAN")
                .andExpect(jsonPath("$.unread").value(1));
        jdbc.update("UPDATE ticket_sla SET ticket_sla_at_risk = TRUE WHERE ticket_id = ?", ticket);
        call(get("/api/notifications?unread=true"), technician, "TECHNICIAN")
                .andExpect(header().string("X-Total-Count", "2"))
                .andExpect(jsonPath("$[0].type").value("SLA_ALERT"));
        call(get("/api/notifications"), supervisor, "SUPERVISOR").andExpect(jsonPath("$.length()").value(1));
        call(get("/api/notifications"), requester, "CUSTOMER").andExpect(jsonPath("$").isEmpty());

        long mine = jdbc.queryForObject("SELECT min(notification_id) FROM notification WHERE user_id = ?", Long.class,
                technician);
        call(put("/api/notifications/" + mine + "/read"), supervisor, "SUPERVISOR").andExpect(status().isNotFound());
        call(put("/api/notifications/" + mine + "/read"), technician, "TECHNICIAN")
                .andExpect(status().isNoContent());
        call(put("/api/notifications/read-all"), technician, "TECHNICIAN").andExpect(status().isNoContent());
        call(get("/api/notifications/unread-count"), technician, "TECHNICIAN")
                .andExpect(jsonPath("$.unread").value(0));
    }

    @Test
    void theReviewInboxProfileAndCatalogsAreAvailable() throws Exception {
        jdbc.update("""
                INSERT INTO agent_decision (ticket_id, agent_decision_type, agent_decision_justification,
                    agent_decision_confidence, agent_decision_review_status, agent_decision_payload)
                VALUES (?, 'TRIAGE', 'Baja confianza', 0.4, 'PENDING', '{"urgency": 3}'::jsonb)
                """, ticket);

        call(get("/api/agent/decisions/pending"), admin, "ADMIN").andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "1"))
                .andExpect(jsonPath("$[0].ticketId").value(ticket))
                .andExpect(jsonPath("$[0].payload.urgency").value(3));
        call(get("/api/agent/decisions/pending"), supervisor, "SUPERVISOR").andExpect(status().isForbidden());
        call(get("/api/me"), requester, "CUSTOMER").andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.customerName").value("Acme"));
        call(get("/api/catalog/priorities"), requester, "CUSTOMER").andExpect(jsonPath("$[0].name").value("LOW"));
        call(get("/api/catalog/categories"), technician, "TECHNICIAN")
                .andExpect(jsonPath("$[0].name").value("Redes"));
        call(get("/api/tickets/mine"), requester, "CUSTOMER").andExpect(header().string("X-Total-Count", "1"));
    }

    private long assignedTicket(String title, long technicianId) {
        long id = data.newTicket(requester, title);
        jdbc.update("""
                UPDATE ticket SET category_id = ?, priority_id = ?,
                    status_id = (SELECT ticket_status_id FROM ticket_status WHERE ticket_status_name = 'ASSIGNED')
                WHERE ticket_id = ?
                """, category, priority("HIGH"), id);
        jdbc.update("""
                INSERT INTO ticket_sla (ticket_id, ticket_sla_response_due_at, ticket_sla_resolution_due_at)
                VALUES (?, now() + interval '1 hour', now() + interval '8 hours')
                """, id);
        // En el pasado: la base exige que una asignacion no termine antes de empezar (el reloj de la prueba es fijo)
        data.openAssignment(technicianId, id, Instant.now().minus(Duration.ofHours(1)));
        return id;
    }

    private long priority(String name) {
        return jdbc.queryForObject("SELECT priority_id FROM priority WHERE priority_name = ?", Long.class, name);
    }

    private long openAssignments() {
        return jdbc.queryForObject("SELECT count(*) FROM ticket_assignment WHERE ticket_id = ? "
                + "AND ticket_assignment_ended_at IS NULL", Long.class, ticket);
    }

    private ResultActions changeStatus(long user, String role, String body) throws Exception {
        return call(json(put("/api/tickets/" + ticket + "/status"), body), user, role);
    }

    private ResultActions comment(long user, String role, String content, boolean internal) throws Exception {
        return call(json(post("/api/tickets/" + ticket + "/comments"),
                "{\"content\":\"" + content + "\",\"internal\":" + internal + "}"), user, role);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions call(MockHttpServletRequestBuilder request, long user, String role) throws Exception {
        return mvc.perform(request.with(jwt().jwt(j -> j.subject(String.valueOf(user)))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role))));
    }
}
