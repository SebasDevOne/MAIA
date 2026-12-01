package com.maia.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.maia.agent.application.exception.InvalidReviewException;
import com.maia.agent.application.exception.ManualAssignmentRejectedException;
import com.maia.agent.application.exception.TechnicianNotFoundException;
import com.maia.agent.application.exception.TicketNotFoundException;
import com.maia.agent.application.port.in.AssignTicketManuallyUseCase;
import com.maia.agent.application.port.in.ReviewAgentDecisionUseCase;
import com.maia.agent.support.AbstractAgentIT;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

/** Asignacion manual tras la revision, contra Postgres real. */
class ManualAssignmentIT extends AbstractAgentIT {

    @Autowired
    private AssignTicketManuallyUseCase assignment;
    @Autowired
    private ReviewAgentDecisionUseCase review;
    @Autowired
    private MockMvc mvc;

    private long admin;
    private long category;
    private long requester;

    @BeforeEach
    void scenario() {
        admin = data.user("ADMIN", "asigna@maia.local", "x");
        category = data.category("Redes", 1);
        requester = data.requester(data.customer("ACME", null));
    }

    private long reviewedTicket() {
        long ticket = data.ticketInStatus(requester, "IN_TRIAGE");
        jdbc.update("UPDATE ticket SET category_id = ?, priority_id = "
                + "(SELECT priority_id FROM priority WHERE priority_name = 'HIGH') WHERE ticket_id = ?", category, ticket);
        return ticket;
    }

    private long pendingDecision(long ticket) {
        jdbc.update("UPDATE ticket SET ticket_requires_review = true WHERE ticket_id = ?", ticket);
        return jdbc.queryForObject("""
                INSERT INTO agent_decision (ticket_id, agent_decision_type, agent_decision_justification, agent_decision_confidence, agent_decision_review_status)
                VALUES (?, 'TRIAGE', 'm', 0, 'PENDING') RETURNING agent_decision_id
                """, Long.class, ticket);
    }

    @Test
    void aReviewedTicketCanBeAssignedAndKeepsItsAuthor() throws Exception {
        long ticket = reviewedTicket();
        review.confirm(pendingDecision(ticket), admin);
        long technician = data.technician(1, 5, true);

        mvc.perform(post("/api/agent/tickets/" + ticket + "/assignment")
                        .with(jwt().jwt(j -> j.subject(String.valueOf(admin)))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"technicianId\":" + technician + "}"))
                .andExpect(status().isNoContent());

        assertThat(data.status(ticket)).isEqualTo("ASSIGNED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ticket_assignment WHERE ticket_id = ? "
                + "AND technician_id = ? AND assigned_by = ? AND decision_id IS NULL AND ticket_assignment_ended_at IS NULL",
                Long.class, ticket, technician, admin)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ticket_status_history WHERE ticket_id = ? "
                + "AND changed_by = ? AND ticket_status_history_reason = 'Asignacion manual'", Long.class, ticket, admin)).isEqualTo(1);
    }

    @Test
    void onlyAdminsCanAssign() throws Exception {
        mvc.perform(post("/api/agent/tickets/1/assignment")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TECHNICIAN")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"technicianId\":1}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsTicketsAndTechniciansThatAreNotReady() {
        long technician = data.technician(1, 1, true);
        long pending = reviewedTicket();
        pendingDecision(pending);
        long unclassified = data.ticketInStatus(requester, "IN_TRIAGE");
        long inNew = data.newTicket(requester, "Nuevo");
        long ready = reviewedTicket();

        assertThatThrownBy(() -> assignment.assign(9999L, technician, admin))
                .isInstanceOf(TicketNotFoundException.class);
        for (long ticket : new long[]{pending, unclassified, inNew}) {
            assertThatThrownBy(() -> assignment.assign(ticket, technician, admin))
                    .isInstanceOf(ManualAssignmentRejectedException.class);
        }
        assertThatThrownBy(() -> assignment.assign(ready, admin, admin))
                .isInstanceOf(TechnicianNotFoundException.class);
        assertThatThrownBy(() -> assignment.assign(ready, data.technician(1, 5, false), admin))
                .isInstanceOf(ManualAssignmentRejectedException.class);

        assignment.assign(ready, technician, admin);
        // Capacidad 1: ya esta lleno
        long another = reviewedTicket();
        assertThatThrownBy(() -> assignment.assign(another, technician, admin))
                .isInstanceOf(ManualAssignmentRejectedException.class);
    }

    @Test
    void simultaneousAssignmentsNeverExceedTheCapacity() {
        long technician = data.technician(1, 2, true);
        List<Long> readyTickets = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            readyTickets.add(reviewedTicket());
        }

        List<CompletableFuture<Void>> calls = readyTickets.stream()
                .map(ticket -> CompletableFuture.runAsync(() -> assignment.assign(ticket, technician, admin)))
                .toList();
        calls.forEach(call -> call.exceptionally(ex -> null).join());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM ticket_assignment WHERE technician_id = ?",
                Long.class, technician)).isEqualTo(2);
    }

    @Test
    void anUnclassifiedTicketMustBeCorrectedWithPriority() {
        long ticket = data.ticketInStatus(requester, "IN_TRIAGE");
        long decision = pendingDecision(ticket);

        assertThatThrownBy(() -> review.confirm(decision, admin)).isInstanceOf(InvalidReviewException.class);
        assertThatThrownBy(() -> review.correct(decision, admin, category, null))
                .isInstanceOf(InvalidReviewException.class);

        review.correct(decision, admin, category,
                jdbc.queryForObject("SELECT priority_id FROM priority WHERE priority_name = 'LOW'", Long.class));
        assignment.assign(ticket, data.technician(1, 5, true), admin);
        assertThat(data.status(ticket)).isEqualTo("ASSIGNED");
    }
}
