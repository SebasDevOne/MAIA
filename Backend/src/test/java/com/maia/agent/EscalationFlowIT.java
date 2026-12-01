package com.maia.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.maia.agent.application.port.in.ScanAtRiskTicketsUseCase;
import com.maia.agent.application.port.in.ScanAtRiskTicketsUseCase.ScanReport;
import com.maia.agent.support.AbstractAgentIT;
import com.maia.shared.event.TicketCreatedEvent;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** HU-15 y HU-16 de punta a punta con un reloj controlado. */
class EscalationFlowIT extends AbstractAgentIT {

    @Autowired
    private ScanAtRiskTicketsUseCase escalation;

    private long category;
    private long requester;
    private Instant t0;

    @BeforeEach
    void setUpScenario() {
        category = data.category("Infraestructura", 1);
        requester = data.requester(data.customer("ACME", "STANDARD"));
        // 4 x 3 x 1.00 = 12.00 -> HIGH: resolucion 480 min, escalar al 90 %, maximo 2 reasignaciones
        llm.respond(category, 4, 3, "0.95");
        t0 = clock.instant();
    }

    @Test
    void atRiskTicketIsReassignedThenEscalatedThenHandedOffAtTheLimit() {
        long techA = technician(1, 5);
        long techB = technician(1, 3);
        long techC = technician(2, 1);
        long ticket = triagedTicket("Servidor lento");
        assertThat(currentTechnician(ticket)).isEqualTo(techA);

        // 1) En riesgo al 6 % del tiempo: reasigna a otro tecnico del mismo nivel
        markAtRisk(ticket);
        clock.set(t0.plus(Duration.ofMinutes(30)));
        assertThat(escalation.scan()).isEqualTo(new ScanReport(1, 1, 0, 0, 0, 0));

        assertThat(currentTechnician(ticket)).isEqualTo(techB);
        assertThat(data.status(ticket)).isEqualTo("ASSIGNED");
        assertThat(intColumn(ticket, "ticket_auto_reassignment_count")).isEqualTo(1);
        assertThat(slaFlag(ticket)).isFalse();
        assertThat(jdbc.queryForObject("SELECT ticket_sla_last_evaluated_at FROM ticket_sla WHERE ticket_id = ?",
                Timestamp.class, ticket).toInstant()).isEqualTo(t0.plus(Duration.ofMinutes(30)));
        Map<String, Object> closed = jdbc.queryForMap(
                "SELECT ticket_assignment_end_reason, ticket_assignment_ended_at FROM ticket_assignment WHERE ticket_id = ? AND technician_id = ?",
                ticket, techA);
        assertThat(closed.get("ticket_assignment_end_reason")).isEqualTo("REASSIGNED");
        assertThat(decision(ticket, "REASSIGNMENT").get("agent_decision_confidence").toString()).isEqualTo("1.000");
        // ASSIGNED -> ASSIGNED no es un cambio de estado: no hay fila nueva de historial
        assertThat(historyRows(ticket)).isEqualTo(3);

        // 2) Enfriamiento: la asignacion tiene 5 minutos, no se toca
        markAtRisk(ticket);
        clock.set(t0.plus(Duration.ofMinutes(35)));
        assertThat(escalation.scan()).isEqualTo(new ScanReport(1, 0, 0, 0, 1, 0));
        assertThat(currentTechnician(ticket)).isEqualTo(techB);
        assertThat(slaFlag(ticket)).isTrue();

        // 3) Al 90 % del tiempo: escala de nivel 1 a 2 y reasigna a un tecnico de ese nivel
        clock.set(t0.plus(Duration.ofMinutes(432)));
        assertThat(escalation.scan()).isEqualTo(new ScanReport(1, 0, 1, 0, 0, 0));

        assertThat(currentTechnician(ticket)).isEqualTo(techC);
        assertThat(data.status(ticket)).isEqualTo("ESCALATED");
        assertThat(intColumn(ticket, "ticket_required_support_level")).isEqualTo(2);
        assertThat(intColumn(ticket, "ticket_auto_reassignment_count")).isEqualTo(2);
        Map<String, Object> escalationDecision = decision(ticket, "ESCALATION");
        assertThat(jdbc.queryForObject("""
                SELECT h.decision_id FROM ticket_status_history h JOIN ticket_status s ON s.ticket_status_id = h.new_status_id
                WHERE h.ticket_id = ? AND s.ticket_status_name = 'ESCALATED'""", Long.class, ticket))
                .isEqualTo(escalationDecision.get("agent_decision_id"));
        assertThat(jdbc.queryForObject("SELECT ticket_assignment_end_reason FROM ticket_assignment WHERE ticket_id = ? "
                + "AND technician_id = ?", String.class, ticket, techB)).isEqualTo("ESCALATED");

        // 4) Limite de reasignaciones (2/2): el agente se detiene y entrega a un humano
        markAtRisk(ticket);
        clock.set(t0.plus(Duration.ofMinutes(450)));
        assertThat(escalation.scan()).isEqualTo(new ScanReport(1, 0, 0, 1, 0, 0));

        assertThat(currentTechnician(ticket)).isEqualTo(techC);
        assertThat(jdbc.queryForObject("SELECT ticket_requires_review FROM ticket WHERE ticket_id = ?", Boolean.class, ticket)).isTrue();
        Map<String, Object> handoff = decision(ticket, "HANDOFF");
        assertThat(handoff.get("agent_decision_review_status")).isEqualTo("PENDING");
        assertThat(handoff.get("agent_decision_justification").toString()).contains("limite de reasignaciones").contains("2/2");

        // 5) El ticket sale del barrido
        assertThat(escalation.scan().candidates()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ticket_status_history WHERE ticket_id = ? "
                + "AND decision_id IS NULL AND changed_by IS NULL", Integer.class, ticket)).isZero();
    }

    @Test
    void withoutAnotherEligibleTechnicianTheAgentHandsOff() {
        long onlyTech = technician(1, 4);
        long ticket = triagedTicket("Solo un tecnico");

        markAtRisk(ticket);
        clock.set(t0.plus(Duration.ofMinutes(60)));
        assertThat(escalation.scan().handedOff()).isEqualTo(1);

        assertThat(currentTechnician(ticket)).isEqualTo(onlyTech);
        assertThat(decision(ticket, "HANDOFF").get("agent_decision_justification").toString())
                .contains("no hay otro tecnico elegible");
        assertThat(intColumn(ticket, "ticket_auto_reassignment_count")).isZero();
    }

    @Test
    void escalationWithoutHigherLevelTechnicianHandsOff() {
        technician(1, 4);
        technician(1, 2);
        long ticket = triagedTicket("Sin nivel 2");

        markAtRisk(ticket);
        clock.set(t0.plus(Duration.ofMinutes(440)));
        assertThat(escalation.scan().handedOff()).isEqualTo(1);

        assertThat(intColumn(ticket, "ticket_required_support_level")).isEqualTo(1);
        assertThat(decision(ticket, "HANDOFF").get("agent_decision_justification").toString()).contains("nivel >= 2");
    }

    @Test
    void ticketsNotActionableByTheAgentAreNotScanned() {
        long tech = technician(1, 4);
        long resolved = data.ticketInStatus(requester, "RESOLVED");
        long underReview = data.ticketInStatus(requester, "ASSIGNED");
        jdbc.update("UPDATE ticket SET ticket_requires_review = true WHERE ticket_id = ?", underReview);
        long inactive = data.ticketInStatus(requester, "ASSIGNED");
        jdbc.update("UPDATE ticket SET ticket_active = false WHERE ticket_id = ?", inactive);
        for (long t : new long[] {resolved, underReview, inactive}) {
            data.openAssignment(tech, t);
            jdbc.update("""
                    INSERT INTO ticket_sla (ticket_id, ticket_sla_response_due_at, ticket_sla_resolution_due_at, ticket_sla_at_risk)
                    VALUES (?, now(), now() + interval '1 hour', true)""", t);
        }

        assertThat(escalation.scan().candidates()).isZero();
    }

    private long technician(int level, int skill) {
        long tech = data.technician(level, 5, true);
        data.skill(tech, category, skill);
        return tech;
    }

    private long triagedTicket(String title) {
        long ticket = data.newTicket(requester, title, t0);
        publishInTransaction(new TicketCreatedEvent(ticket));
        await().atMost(Duration.ofSeconds(10)).until(() -> "ASSIGNED".equals(data.status(ticket)));
        return ticket;
    }

    /** Lo que haria HU-14 (otro modulo) al detectar riesgo. */
    private void markAtRisk(long ticket) {
        jdbc.update("UPDATE ticket_sla SET ticket_sla_at_risk = true WHERE ticket_id = ?", ticket);
    }

    private boolean slaFlag(long ticket) {
        return jdbc.queryForObject("SELECT ticket_sla_at_risk FROM ticket_sla WHERE ticket_id = ?", Boolean.class, ticket);
    }

    private long currentTechnician(long ticket) {
        return jdbc.queryForObject("SELECT technician_id FROM ticket_assignment WHERE ticket_id = ? "
                + "AND ticket_assignment_ended_at IS NULL", Long.class, ticket);
    }

    private int intColumn(long ticket, String column) {
        return jdbc.queryForObject("SELECT " + column + " FROM ticket WHERE ticket_id = ?", Integer.class, ticket);
    }

    private int historyRows(long ticket) {
        return jdbc.queryForObject("SELECT count(*) FROM ticket_status_history WHERE ticket_id = ?", Integer.class,
                ticket);
    }

    private Map<String, Object> decision(long ticket, String type) {
        return jdbc.queryForMap("SELECT agent_decision_id, agent_decision_confidence, agent_decision_review_status, agent_decision_justification FROM agent_decision "
                + "WHERE ticket_id = ? AND agent_decision_type = ? ORDER BY agent_decision_id DESC LIMIT 1", ticket, type);
    }
}
