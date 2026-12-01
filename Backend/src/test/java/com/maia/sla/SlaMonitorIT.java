package com.maia.sla;

import static org.assertj.core.api.Assertions.assertThat;

import com.maia.agent.support.AbstractAgentIT;
import com.maia.sla.application.port.in.EvaluateSlaUseCase;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** HU-14 contra Postgres real: HIGH tiene resolucion 480 min y alerta al 70 % (se siembra en V2). */
class SlaMonitorIT extends AbstractAgentIT {

    @Autowired
    private EvaluateSlaUseCase evaluateSla;

    private long requester;
    private Instant t0;

    @BeforeEach
    void setUpScenario() {
        requester = data.requester(data.customer("ACME", "STANDARD"));
        t0 = clock.instant();
    }

    private long ticketWithSla(String status, String priority) {
        long ticket = data.newTicket(requester, "Ticket " + status, t0);
        jdbc.update("""
                UPDATE ticket
                SET status_id = (SELECT ticket_status_id FROM ticket_status WHERE ticket_status_name = ?),
                    priority_id = (SELECT priority_id FROM priority WHERE priority_name = ?)
                WHERE ticket_id = ?
                """, status, priority, ticket);
        jdbc.update("INSERT INTO ticket_sla (ticket_id, ticket_sla_response_due_at, ticket_sla_resolution_due_at) VALUES (?, ?, ?)",
                ticket, Timestamp.from(t0.plus(Duration.ofMinutes(60))), Timestamp.from(t0.plus(Duration.ofMinutes(480))));
        return ticket;
    }

    private Map<String, Object> sla(long ticket) {
        return jdbc.queryForMap("SELECT ticket_sla_at_risk, ticket_sla_breached, ticket_sla_first_response_at FROM ticket_sla WHERE ticket_id = ?",
                ticket);
    }

    @Test
    void marksAtRiskOnlyAfterThePolicyThreshold() {
        long ticket = ticketWithSla("ASSIGNED", "HIGH");
        // Respondido a tiempo: asi solo se evalua el plazo de resolucion
        jdbc.update("UPDATE ticket_sla SET ticket_sla_first_response_at = ? WHERE ticket_id = ?",
                Timestamp.from(t0.plus(Duration.ofMinutes(10))), ticket);

        clock.set(t0.plus(Duration.ofMinutes(300))); // 62.5 % < 70 %
        evaluateSla.evaluate();
        assertThat(sla(ticket).get("ticket_sla_at_risk")).isEqualTo(false);

        clock.set(t0.plus(Duration.ofMinutes(340))); // 70.8 % >= 70 %
        evaluateSla.evaluate();
        assertThat(sla(ticket).get("ticket_sla_at_risk")).isEqualTo(true);
        assertThat(sla(ticket).get("ticket_sla_breached")).isEqualTo(false);
    }

    @Test
    void marksBreachWhenTheResolutionDueDatePasses() {
        long ticket = ticketWithSla("IN_PROGRESS", "HIGH");

        clock.set(t0.plus(Duration.ofMinutes(481)));
        EvaluateSlaUseCase.EvaluationReport report = evaluateSla.evaluate();

        assertThat(report.breached()).isEqualTo(1);
        assertThat(sla(ticket).get("ticket_sla_breached")).isEqualTo(true);
        assertThat(sla(ticket).get("ticket_sla_at_risk")).isEqualTo(true);
    }

    @Test
    void derivesTheFirstResponseFromTheFirstTechnicianComment() {
        long ticket = ticketWithSla("ASSIGNED", "HIGH");
        long technician = data.technician(1, 5, true);
        Instant commentAt = t0.plus(Duration.ofMinutes(20));
        jdbc.update("INSERT INTO ticket_comment (ticket_id, author_id, ticket_comment_content, ticket_comment_created_at) VALUES (?, ?, 'Lo reviso', ?)",
                ticket, technician, Timestamp.from(commentAt));

        clock.set(t0.plus(Duration.ofMinutes(30)));
        evaluateSla.evaluate();

        Timestamp stored = (Timestamp) sla(ticket).get("ticket_sla_first_response_at");
        assertThat(stored.toInstant()).isEqualTo(commentAt);
    }

    @Test
    void ignoresResolvedClosedAndDeletedTickets() {
        long resolved = ticketWithSla("RESOLVED", "HIGH");
        long closed = ticketWithSla("CLOSED", "HIGH");
        long deleted = ticketWithSla("ASSIGNED", "HIGH");
        jdbc.update("UPDATE ticket SET ticket_active = FALSE WHERE ticket_id = ?", deleted);

        clock.set(t0.plus(Duration.ofMinutes(500)));
        EvaluateSlaUseCase.EvaluationReport report = evaluateSla.evaluate();

        assertThat(report.evaluated()).isZero();
        assertThat(sla(resolved).get("ticket_sla_at_risk")).isEqualTo(false);
        assertThat(sla(closed).get("ticket_sla_breached")).isEqualTo(false);
        assertThat(sla(deleted).get("ticket_sla_breached")).isEqualTo(false);
    }

    @Test
    void aTicketWithoutPriorityUsesTheDefaultThreshold() {
        long ticket = ticketWithSla("ASSIGNED", "HIGH");
        jdbc.update("UPDATE ticket SET priority_id = NULL WHERE ticket_id = ?", ticket);

        clock.set(t0.plus(Duration.ofMinutes(400))); // 83 % >= 70 % por defecto
        evaluateSla.evaluate();

        assertThat(sla(ticket).get("ticket_sla_at_risk")).isEqualTo(true);
    }
}
