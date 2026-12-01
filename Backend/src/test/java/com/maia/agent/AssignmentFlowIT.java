package com.maia.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.maia.agent.support.AbstractAgentIT;
import com.maia.shared.event.TicketCreatedEvent;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** HU-12 de punta a punta: ticket nuevo -> triage -> asignado (o sin asignar con motivo). */
class AssignmentFlowIT extends AbstractAgentIT {

    private long category;
    private long requester;

    @BeforeEach
    void setUpCatalog() {
        category = data.category("Software", 2);
        requester = data.requester(data.customer("ACME", "STANDARD"));
        llm.respond(category, 3, 3, "0.95");
    }

    @Test
    void newTicketIsTriagedAndAssignedToLeastLoadedEligibleTechnician() {
        long busy = data.technician(2, 5, true);
        data.skill(busy, category, 5);
        long idle = data.technician(3, 5, true);
        data.skill(idle, category, 2);
        data.openAssignment(busy, data.ticketInStatus(requester, "IN_PROGRESS"));

        long ticket = createAndWait("Pantalla azul");

        assertThat(data.status(ticket)).isEqualTo("ASSIGNED");
        Map<String, Object> assignment = jdbc.queryForMap(
                "SELECT technician_id, decision_id, assigned_by FROM ticket_assignment WHERE ticket_id = ?", ticket);
        assertThat(assignment.get("technician_id")).isEqualTo(idle);
        assertThat(assignment.get("assigned_by")).isNull();

        Map<String, Object> decision = jdbc.queryForMap(
                "SELECT agent_decision_id, agent_decision_review_status, agent_decision_confidence FROM agent_decision WHERE ticket_id = ? AND agent_decision_type = 'ASSIGNMENT'",
                ticket);
        assertThat(assignment.get("decision_id")).isEqualTo(decision.get("agent_decision_id"));
        assertThat(decision.get("agent_decision_review_status")).isEqualTo("NOT_REQUIRED");
        assertThat(decision.get("agent_decision_confidence").toString()).isEqualTo("1.000");

        // IN_TRIAGE -> ASSIGNED firmado por la decision ASSIGNMENT
        assertThat(jdbc.queryForObject("""
                SELECT h.decision_id FROM ticket_status_history h
                JOIN ticket_status s ON s.ticket_status_id = h.new_status_id
                WHERE h.ticket_id = ? AND s.ticket_status_name = 'ASSIGNED'""", Long.class, ticket)).isEqualTo(decision.get("agent_decision_id"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ticket_status_history WHERE ticket_id = ? "
                + "AND changed_by IS NULL AND decision_id IS NULL", Integer.class, ticket)).isZero();
    }

    @Test
    void tieOnLoadPrefersHigherSkillThenLowerId() {
        long first = data.technician(2, 5, true);
        data.skill(first, category, 3);
        long second = data.technician(2, 5, true);
        data.skill(second, category, 4);
        long third = data.technician(2, 5, true);
        data.skill(third, category, 4);

        long ticket = createAndWait("Desempate");

        assertThat(assignedTechnician(ticket)).isEqualTo(second);
    }

    @Test
    void finishedTicketsDoNotCountAsLoad() {
        long withClosedWork = data.technician(2, 1, true);
        data.skill(withClosedWork, category, 3);
        data.openAssignment(withClosedWork, data.ticketInStatus(requester, "CLOSED"));

        long ticket = createAndWait("Carga real");

        assertThat(assignedTechnician(ticket)).isEqualTo(withClosedWork);
    }

    @Test
    void ineligibleTechniciansLeaveTicketUnassignedForReview() {
        long unavailable = data.technician(3, 5, false);
        data.skill(unavailable, category, 5);
        long inactiveUser = data.technician(3, 5, true);
        data.skill(inactiveUser, category, 5);
        jdbc.update("UPDATE user_account SET user_active = false WHERE user_id = ?", inactiveUser);
        long inactiveSkill = data.technician(3, 5, true);
        data.skill(inactiveSkill, category, 5);
        jdbc.update("UPDATE technician_skill SET technician_skill_active = false WHERE technician_id = ?", inactiveSkill);
        long lowLevel = data.technician(1, 5, true);
        data.skill(lowLevel, category, 5);
        long full = data.technician(2, 1, true);
        data.skill(full, category, 5);
        data.openAssignment(full, data.ticketInStatus(requester, "ASSIGNED"));
        long otherSpecialty = data.technician(3, 5, true);
        data.skill(otherSpecialty, data.category("Redes", 1), 5);

        long ticket = createAndWait("Nadie puede");

        assertThat(data.status(ticket)).isEqualTo("IN_TRIAGE");
        assertThat(jdbc.queryForObject("SELECT ticket_requires_review FROM ticket WHERE ticket_id = ?", Boolean.class, ticket)).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ticket_assignment WHERE ticket_id = ?", Integer.class,
                ticket)).isZero();
        Map<String, Object> decision = jdbc.queryForMap(
                "SELECT agent_decision_review_status, agent_decision_justification FROM agent_decision WHERE ticket_id = ? AND agent_decision_type = 'ASSIGNMENT'",
                ticket);
        assertThat(decision.get("agent_decision_review_status")).isEqualTo("PENDING");
        assertThat(decision.get("agent_decision_justification").toString()).contains("Sin tecnico elegible");
    }

    @Test
    void concurrentAssignmentsNeverExceedTechnicianCapacity() {
        long onlyOne = data.technician(2, 1, true);
        data.skill(onlyOne, category, 3);
        List<Long> tickets = List.of(data.newTicket(requester, "A"), data.newTicket(requester, "B"),
                data.newTicket(requester, "C"));

        tickets.forEach(t -> publishInTransaction(new TicketCreatedEvent(t)));
        await().atMost(Duration.ofSeconds(15)).until(() -> tickets.stream()
                .allMatch(t -> jdbc.queryForObject("SELECT count(*) FROM agent_decision WHERE ticket_id = ? "
                        + "AND agent_decision_type = 'ASSIGNMENT'", Integer.class, t) == 1));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM ticket_assignment WHERE technician_id = ? "
                + "AND ticket_assignment_ended_at IS NULL", Integer.class, onlyOne)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ticket WHERE ticket_id IN (?, ?, ?) AND ticket_requires_review",
                Integer.class, tickets.get(0), tickets.get(1), tickets.get(2))).isEqualTo(2);
    }

    private long createAndWait(String title) {
        long ticket = data.newTicket(requester, title);
        publishInTransaction(new TicketCreatedEvent(ticket));
        await().atMost(Duration.ofSeconds(10)).until(() -> jdbc.queryForObject(
                "SELECT count(*) FROM agent_decision WHERE ticket_id = ? AND agent_decision_type = 'ASSIGNMENT'", Integer.class,
                ticket) > 0);
        return ticket;
    }

    private long assignedTechnician(long ticket) {
        return jdbc.queryForObject(
                "SELECT technician_id FROM ticket_assignment WHERE ticket_id = ? AND ticket_assignment_ended_at IS NULL", Long.class,
                ticket);
    }
}
