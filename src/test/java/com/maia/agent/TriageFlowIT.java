package com.maia.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.maia.agent.application.port.in.ManageAgentSettingsUseCase;
import com.maia.agent.application.port.in.RecoverPendingTriageUseCase;
import com.maia.agent.support.AbstractAgentIT;
import com.maia.shared.event.TicketCreatedEvent;
import com.maia.shared.event.TicketPriorityChangedEvent;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** HU-10 y HU-24 de punta a punta: evento -> triage -> prioridad, SLA, decision e historial. */
class TriageFlowIT extends AbstractAgentIT {

    @Autowired
    private RecoverPendingTriageUseCase recovery;
    @Autowired
    private ManageAgentSettingsUseCase settings;

    private long networkCategory;
    private long premiumRequester;

    @BeforeEach
    void setUpCatalog() {
        networkCategory = data.category("Redes", 2);
        premiumRequester = data.requester(data.customer("ACME", "PREMIUM"));
        // Un tecnico elegible para que el triage confiable termine asignado (HU-12)
        long technician = data.technician(2, 10, true);
        data.skill(technician, networkCategory, 4);
    }

    @Test
    void confidentTriageClassifiesPrioritizesAndCreatesSla() {
        llm.respond(networkCategory, 4, 3, "0.95");
        long ticket = data.newTicket(premiumRequester, "VPN caida");

        triageThroughEvent(ticket);

        Map<String, Object> row = jdbc.queryForMap("""
                SELECT t.category_id, t.urgency, t.impact, t.priority_score, p.name AS priority,
                       t.required_support_level, t.requires_review
                FROM ticket t JOIN priority p ON p.id = t.priority_id WHERE t.id = ?""", ticket);
        assertThat(row.get("category_id")).isEqualTo(networkCategory);
        assertThat(((Number) row.get("urgency")).intValue()).isEqualTo(4);
        assertThat(((Number) row.get("impact")).intValue()).isEqualTo(3);
        assertThat(row.get("priority_score").toString()).isEqualTo("15.00");   // 4 x 3 x 1.25
        assertThat(row.get("priority")).isEqualTo("HIGH");
        assertThat(((Number) row.get("required_support_level")).intValue()).isEqualTo(2);
        assertThat(row.get("requires_review")).isEqualTo(false);
        assertThat(data.status(ticket)).isEqualTo("ASSIGNED");

        // SLA de HIGH (60 / 480 minutos) contado desde la creacion
        assertThat(minutesFromCreation(ticket, "response_due_at")).isEqualTo(60);
        assertThat(minutesFromCreation(ticket, "resolution_due_at")).isEqualTo(480);

        Map<String, Object> decision = jdbc.queryForMap(
                "SELECT id, justification, review_status, confidence, payload->>'factor' AS factor "
                        + "FROM agent_decision WHERE ticket_id = ? AND type = 'TRIAGE'", ticket);
        assertThat(decision.get("review_status")).isEqualTo("NOT_REQUIRED");
        assertThat(decision.get("justification").toString()).contains("Factor de tipo de cliente aplicado: 1.25 (PREMIUM)");
        assertThat(decision.get("factor")).isEqualTo("1.25");

        // El cambio NEW -> IN_TRIAGE tiene autor: la decision TRIAGE
        Map<String, Object> history = jdbc.queryForMap("""
                SELECT h.decision_id, h.changed_by FROM ticket_status_history h
                JOIN ticket_status s ON s.id = h.new_status_id
                WHERE h.ticket_id = ? AND s.name = 'IN_TRIAGE'""", ticket);
        assertThat(history.get("decision_id")).isEqualTo(decision.get("id"));
        assertThat(history.get("changed_by")).isNull();
    }

    @Test
    void lowConfidenceLeavesTicketForReviewWithPendingDecision() {
        llm.respond(networkCategory, 2, 2, "0.40");
        long ticket = data.newTicket(premiumRequester, "Algo raro");

        triageThroughEvent(ticket);

        assertThat(data.status(ticket)).isEqualTo("IN_TRIAGE");
        assertThat(jdbc.queryForObject("SELECT requires_review FROM ticket WHERE id = ?", Boolean.class, ticket)).isTrue();
        assertThat(jdbc.queryForObject("SELECT review_status FROM agent_decision WHERE ticket_id = ?", String.class,
                ticket)).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ticket_assignment WHERE ticket_id = ?", Integer.class,
                ticket)).isZero();
    }

    @Test
    void unavailableLlmKeepsTicketInNewAndRetriesWithBackoffUntilExhausted() {
        settings.update("TRIAGE_MAX_ATTEMPTS", "2");
        llm.fail("timeout de 20s");
        long ticket = data.newTicket(premiumRequester, "Sin servicio");

        // 1er intento (evento): sigue en NEW, sin decision, reintento en 5 minutos
        publishInTransaction(new TicketCreatedEvent(ticket));
        await().atMost(Duration.ofSeconds(10)).until(() -> retryAttempts(ticket) == 1);
        assertThat(data.status(ticket)).isEqualTo("NEW");
        assertThat(triageDecisions(ticket)).isZero();
        assertThat(nextAttemptAt(ticket)).isEqualTo(clock.instant().plus(Duration.ofMinutes(5)));

        // Antes de la espera la recuperacion no lo toma
        clock.advance(Duration.ofMinutes(4));
        assertThat(recovery.recover()).isZero();

        // 2do intento (ultimo): pasa a revision humana con confianza 0
        clock.advance(Duration.ofMinutes(1));
        assertThat(recovery.recover()).isEqualTo(1);

        assertThat(retryAttempts(ticket)).isEqualTo(2);
        Map<String, Object> decision = jdbc.queryForMap(
                "SELECT confidence, review_status, justification FROM agent_decision WHERE ticket_id = ?", ticket);
        assertThat(decision.get("confidence").toString()).isEqualTo("0.000");
        assertThat(decision.get("review_status")).isEqualTo("PENDING");
        assertThat(decision.get("justification").toString()).contains("2 intento(s)").contains("timeout de 20s");
        assertThat(data.status(ticket)).isEqualTo("IN_TRIAGE");
        assertThat(llm.calls()).isEqualTo(2);
        assertProvisionalMediumSla(ticket);
    }

    @Test
    void ticketIsTriagedNormallyWhenTheServiceComesBack() {
        llm.fail("conexion rechazada");
        long ticket = data.newTicket(premiumRequester, "Vuelve el servicio");
        publishInTransaction(new TicketCreatedEvent(ticket));
        await().atMost(Duration.ofSeconds(10)).until(() -> retryAttempts(ticket) == 1);

        llm.respond(networkCategory, 4, 3, "0.95");
        clock.advance(Duration.ofMinutes(5));
        assertThat(recovery.recover()).isEqualTo(1);

        assertThat(data.status(ticket)).isEqualTo("ASSIGNED");
        assertThat(triageDecisions(ticket)).isEqualTo(1);
        // La fila de reintentos queda como constancia; el ticket ya no esta en NEW y no se vuelve a tomar
        assertThat(retryAttempts(ticket)).isEqualTo(1);
        clock.advance(Duration.ofHours(1));
        assertThat(recovery.recover()).isZero();
    }

    @Test
    void invalidLlmResponseSendsTicketToReviewWithoutRetrying() {
        llm.failWithInvalidResponse("El servicio de IA respondio 400");
        long ticket = data.newTicket(premiumRequester, "Respuesta rota");

        triageThroughEvent(ticket);

        assertThat(data.status(ticket)).isEqualTo("IN_TRIAGE");
        assertThat(jdbc.queryForObject("SELECT justification FROM agent_decision WHERE ticket_id = ?", String.class,
                ticket)).contains("respuesta invalida").contains("400");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ticket_triage_retry WHERE ticket_id = ?", Integer.class,
                ticket)).isZero();
        assertProvisionalMediumSla(ticket);
    }

    @Test
    void provisionalSlaIsReplacedWhenAHumanSetsThePriority() {
        llm.failWithInvalidResponse("400");
        long ticket = data.newTicket(premiumRequester, "Revision humana");
        triageThroughEvent(ticket);
        assertProvisionalMediumSla(ticket);

        // El modulo de revision fija la prioridad y publica el evento
        jdbc.update("UPDATE ticket SET priority_id = (SELECT id FROM priority WHERE name = 'CRITICAL') WHERE id = ?",
                ticket);
        publishInTransaction(new TicketPriorityChangedEvent(ticket));

        await().atMost(Duration.ofSeconds(10))
                .until(() -> minutesFromCreation(ticket, "resolution_due_at") == 240);
        assertThat(minutesFromCreation(ticket, "response_due_at")).isEqualTo(15);
    }

    /** SLA de MEDIUM (240 / 1440 minutos) sin asignarle esa prioridad al ticket. */
    private void assertProvisionalMediumSla(long ticket) {
        assertThat(minutesFromCreation(ticket, "response_due_at")).isEqualTo(240);
        assertThat(minutesFromCreation(ticket, "resolution_due_at")).isEqualTo(1440);
        assertThat(jdbc.queryForObject("SELECT priority_id FROM ticket WHERE id = ?", Long.class, ticket)).isNull();
    }

    @Test
    void customerWithoutTypeUsesNeutralFactor() {
        llm.respond(networkCategory, 3, 2, "0.95");
        long ticket = data.newTicket(data.requester(data.customer("Sin tipo", null)), "Lento");

        triageThroughEvent(ticket);

        assertThat(jdbc.queryForObject("SELECT priority_score FROM ticket WHERE id = ?", String.class, ticket))
                .isEqualTo("6.00");
        assertThat(jdbc.queryForObject("SELECT justification FROM agent_decision WHERE ticket_id = ? AND type = 'TRIAGE'",
                String.class, ticket)).contains("1.00 (cliente sin tipo");
    }

    @Test
    void duplicatedEventIsIdempotent() {
        long ticket = data.newTicket(premiumRequester, "Duplicado");

        triageThroughEvent(ticket);
        publishInTransaction(new TicketCreatedEvent(ticket));
        recovery.recover();

        await().during(Duration.ofMillis(500)).atMost(Duration.ofSeconds(3)).until(() -> true);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM agent_decision WHERE ticket_id = ? AND type = 'TRIAGE'",
                Integer.class, ticket)).isEqualTo(1);
        assertThat(llm.calls()).isEqualTo(1);
    }

    @Test
    void recoveryPicksUpTicketsWhoseEventWasLost() {
        long stale = data.newTicket(premiumRequester, "Evento perdido", Instant.now().minus(Duration.ofMinutes(10)));
        long fresh = data.newTicket(premiumRequester, "Recien creado");

        int processed = recovery.recover();

        assertThat(processed).isEqualTo(1);
        assertThat(data.status(stale)).isEqualTo("ASSIGNED");
        assertThat(data.status(fresh)).isEqualTo("NEW");
    }

    @Test
    void priorityChangeRecalculatesSla() {
        llm.respond(networkCategory, 4, 3, "0.95");
        long ticket = data.newTicket(premiumRequester, "Cambio de prioridad");
        triageThroughEvent(ticket);
        assertThat(minutesFromCreation(ticket, "resolution_due_at")).isEqualTo(480);

        // Un supervisor (otro modulo) sube la prioridad a CRITICAL y publica el evento
        jdbc.update("UPDATE ticket SET priority_id = (SELECT id FROM priority WHERE name = 'CRITICAL') WHERE id = ?",
                ticket);
        publishInTransaction(new TicketPriorityChangedEvent(ticket));

        await().atMost(Duration.ofSeconds(10))
                .until(() -> minutesFromCreation(ticket, "resolution_due_at") == 240);
        assertThat(minutesFromCreation(ticket, "response_due_at")).isEqualTo(15);
    }

    private int retryAttempts(long ticket) {
        return jdbc.query("SELECT attempts FROM ticket_triage_retry WHERE ticket_id = ?",
                rs -> rs.next() ? rs.getInt(1) : 0, ticket);
    }

    private Instant nextAttemptAt(long ticket) {
        return jdbc.queryForObject("SELECT next_attempt_at FROM ticket_triage_retry WHERE ticket_id = ?",
                java.sql.Timestamp.class, ticket).toInstant();
    }

    private int triageDecisions(long ticket) {
        return jdbc.queryForObject("SELECT count(*) FROM agent_decision WHERE ticket_id = ? AND type = 'TRIAGE'",
                Integer.class, ticket);
    }

    private void triageThroughEvent(long ticket) {
        publishInTransaction(new TicketCreatedEvent(ticket));
        await().atMost(Duration.ofSeconds(10)).until(() -> jdbc.queryForObject(
                "SELECT count(*) FROM agent_decision WHERE ticket_id = ? AND type = 'TRIAGE'", Integer.class,
                ticket) > 0);
        await().atMost(Duration.ofSeconds(5)).until(() -> !"NEW".equals(data.status(ticket)));
    }

    private long minutesFromCreation(long ticket, String column) {
        return jdbc.queryForObject("SELECT round(extract(epoch FROM (s." + column + " - t.created_at)) / 60) "
                + "FROM ticket_sla s JOIN ticket t ON t.id = s.ticket_id WHERE t.id = ?", Long.class, ticket);
    }
}
