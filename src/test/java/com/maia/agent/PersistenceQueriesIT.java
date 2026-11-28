package com.maia.agent;

import static org.assertj.core.api.Assertions.assertThat;

import com.maia.agent.application.port.out.AgentSettingsPort;
import com.maia.agent.application.port.out.AtRiskTicketPort;
import com.maia.agent.application.port.out.ClassificationCatalogPort;
import com.maia.agent.application.port.out.DecisionLogPort;
import com.maia.agent.application.port.out.DecisionLogPort.AgentDecisionRecord;
import com.maia.agent.application.port.out.DecisionQueryPort;
import com.maia.agent.application.port.out.DecisionReviewPort;
import com.maia.agent.application.port.out.SlaPolicyPort;
import com.maia.agent.application.port.out.SolutionSearchPort;
import com.maia.agent.application.port.out.StatusTransitionPort;
import com.maia.agent.application.port.out.SuggestionPort;
import com.maia.agent.application.port.out.TechnicianPort;
import com.maia.agent.application.port.out.TicketPort;
import com.maia.agent.application.port.out.TriageRetryPort;
import com.maia.agent.domain.model.DecisionType;
import com.maia.agent.domain.model.PriorityRange;
import com.maia.agent.domain.model.ReviewStatus;
import com.maia.agent.domain.model.TicketStatus;
import com.maia.agent.support.AbstractAgentIT;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Cada consulta de los adaptadores de persistencia, contra Postgres real. */
class PersistenceQueriesIT extends AbstractAgentIT {

    @Autowired
    private ClassificationCatalogPort catalog;
    @Autowired
    private SlaPolicyPort slaPolicies;
    @Autowired
    private StatusTransitionPort transitions;
    @Autowired
    private TechnicianPort technicians;
    @Autowired
    private TicketPort tickets;
    @Autowired
    private AtRiskTicketPort atRisk;
    @Autowired
    private TriageRetryPort retries;
    @Autowired
    private SolutionSearchPort search;
    @Autowired
    private SuggestionPort suggestions;
    @Autowired
    private DecisionLogPort decisionLog;
    @Autowired
    private DecisionQueryPort decisionQuery;
    @Autowired
    private DecisionReviewPort review;
    @Autowired
    private AgentSettingsPort agentSettings;
    @Autowired
    private PlatformTransactionManager txManager;

    private <T> T inTx(Supplier<T> work) {
        return new TransactionTemplate(txManager).execute(status -> work.get());
    }

    private long article(long categoryId, String title, String content, boolean active) {
        long author = data.user("ADMIN", "autor" + System.nanoTime() + "@maia.local", "x");
        return jdbc.queryForObject("""
                INSERT INTO solution_article (category_id, created_by, solution_article_title, solution_article_content, solution_article_active)
                VALUES (?, ?, ?, ?, ?) RETURNING solution_article_id
                """, Long.class, categoryId, author, title, content, active);
    }

    private long ticket() {
        return data.newTicket(data.requester(data.customer("C" + System.nanoTime(), "STANDARD")), "Falla de red");
    }

    @Test
    void readsCatalogs() {
        long networks = data.category("Redes", 2);
        data.category("Aplicaciones", 1);
        jdbc.update("INSERT INTO category (category_name, category_active) VALUES ('Vieja', false)");

        assertThat(catalog.findActiveCategories()).extracting("name").containsExactly("Aplicaciones", "Redes");
        assertThat(catalog.findCategory(networks)).get().extracting("minSupportLevel").isEqualTo(2);
        assertThat(catalog.findCategory(9999L)).isEmpty();
        assertThat(catalog.findPriorityRanges()).extracting(PriorityRange::name)
                .containsExactly("LOW", "MEDIUM", "HIGH", "CRITICAL");

        Long highId = catalog.findPriorityRanges().get(2).id();
        assertThat(slaPolicies.findByPriorityId(highId)).get().satisfies(policy -> {
            assertThat(policy.priorityId()).isEqualTo(highId);
            assertThat(policy.responseMinutes()).isEqualTo(60);
            assertThat(policy.resolutionMinutes()).isEqualTo(480);
            assertThat(policy.escalationThresholdPct()).isEqualTo(90);
            assertThat(policy.maxAutoReassignments()).isEqualTo(2);
        });
        assertThat(slaPolicies.findByPriorityId(9999L)).isEmpty();
    }

    @Test
    void checksAgentTransitions() {
        assertThat(transitions.isAllowedForAgent(TicketStatus.NEW, TicketStatus.IN_TRIAGE)).isTrue();
        // Permitida para TECHNICIAN, no para AGENT
        assertThat(transitions.isAllowedForAgent(TicketStatus.ASSIGNED, TicketStatus.IN_PROGRESS)).isFalse();
    }

    @Test
    void findsEligibleTechniciansWithTheirLoad() {
        long category = data.category("Redes", 1);
        long eligible = data.technician(2, 5, true);
        data.skill(eligible, category, 4);
        data.skill(data.technician(2, 5, false), category, 5);
        data.skill(data.technician(1, 5, true), category, 5);
        data.technician(3, 5, true);
        data.openAssignment(eligible, ticket());
        data.openAssignment(eligible, data.ticketInStatus(data.requester(data.customer("X", null)), "CLOSED"));

        assertThat(inTx(() -> technicians.findEligible(category, 2))).singleElement().satisfies(t -> {
            assertThat(t.technicianId()).isEqualTo(eligible);
            assertThat(t.supportLevel()).isEqualTo(2);
            assertThat(t.skillLevel()).isEqualTo(4);
            assertThat(t.currentLoad()).isEqualTo(1);
            assertThat(t.maxCapacity()).isEqualTo(5);
        });
        assertThat(inTx(() -> technicians.lockAndReload(eligible, category, 2))).get()
                .extracting("currentLoad").isEqualTo(1);
        assertThat(inTx(() -> technicians.lockAndReload(eligible, category, 3))).isEmpty();
    }

    @Test
    void findsStaleTicketsAndTracksRetries() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        long requester = data.requester(data.customer("ACME", null));
        long lost = data.newTicket(requester, "Perdido", now.minusSeconds(3600));
        data.newTicket(requester, "Reciente", now);
        long waiting = data.newTicket(requester, "Esperando", now.minusSeconds(3600));
        long due = data.newTicket(requester, "Vencido", now.minusSeconds(7200));

        assertThat(inTx(() -> retries.failedAttempts(waiting))).isZero();
        inTx(() -> {
            retries.recordFailedAttempt(waiting, 1, now.plusSeconds(600), "caido", now);
            retries.recordFailedAttempt(due, 1, now.plusSeconds(600), "caido", now);
            retries.recordFailedAttempt(due, 2, now.minusSeconds(60), null, now);
            return null;
        });

        assertThat(inTx(() -> retries.failedAttempts(due))).isEqualTo(2);
        assertThat(tickets.findStaleNewTicketIds(now.minusSeconds(300), now, 10)).containsExactly(lost, due);
        assertThat(tickets.findStaleNewTicketIds(now.minusSeconds(300), now, 1)).containsExactly(lost);
    }

    @Test
    void findsOnlyTicketsTheAgentCanActOn() {
        long requester = data.requester(data.customer("ACME", null));
        long later = data.ticketInStatus(requester, "ASSIGNED");
        long sooner = data.ticketInStatus(requester, "IN_PROGRESS");
        long resolved = data.ticketInStatus(requester, "RESOLVED");
        long inReview = data.ticketInStatus(requester, "ASSIGNED");
        jdbc.update("UPDATE ticket SET ticket_requires_review = true WHERE ticket_id = ?", inReview);
        String sql = """
                INSERT INTO ticket_sla (ticket_id, ticket_sla_response_due_at, ticket_sla_resolution_due_at, ticket_sla_at_risk)
                VALUES (?, now(), now() + make_interval(hours => ?), true)
                """;
        jdbc.update(sql, later, 5);
        jdbc.update(sql, sooner, 1);
        jdbc.update(sql, resolved, 1);
        jdbc.update(sql, inReview, 1);

        assertThat(inTx(() -> atRisk.findCandidateIds(10))).containsExactly(sooner, later);
        assertThat(inTx(() -> atRisk.findCandidateIds(1))).containsExactly(sooner);
    }

    @Test
    void searchesArticlesWithAndWithoutCategory() {
        long networks = data.category("Redes", 1);
        long apps = data.category("Aplicaciones", 1);
        long vpn = article(networks, "Configurar la VPN", "Pasos para la conexion remota ".repeat(20), true);
        long other = article(apps, "VPN en la aplicacion", "Otra guia", true);
        article(networks, "VPN antigua", "Obsoleta", false);

        assertThat(search.searchByText("problema con la vpn", networks, 5)).singleElement().satisfies(m -> {
            assertThat(m.articleId()).isEqualTo(vpn);
            assertThat(m.snippet()).hasSize(200);
            assertThat(m.score()).isPositive();
        });
        // Ticket aun sin categoria: busca en toda la base de conocimiento
        assertThat(search.searchByText("problema con la vpn", null, 5)).extracting("articleId")
                .containsExactlyInAnyOrder(vpn, other);
        assertThat(search.searchByText("a de", networks, 5)).isEmpty();
    }

    @Test
    void savesListsAndAnswersSuggestions() {
        long category = data.category("Redes", 1);
        long articleId = article(category, "Configurar la VPN", "Contenido", true);
        long ticketId = ticket();

        Long id = suggestions.saveArticleSuggestion(ticketId, articleId, new BigDecimal("0.5000"));
        assertThat(suggestions.saveArticleSuggestion(ticketId, articleId, BigDecimal.ONE)).isNull();
        assertThat(suggestions.respond(id, true)).isTrue();
        assertThat(suggestions.respond(9999L, true)).isFalse();

        assertThat(suggestions.findByTicket(ticketId)).singleElement().satisfies(view -> {
            assertThat(view.id()).isEqualTo(id);
            assertThat(view.articleId()).isEqualTo(articleId);
            assertThat(view.articleTitle()).isEqualTo("Configurar la VPN");
            assertThat(view.articleSnippet()).isEqualTo("Contenido");
            assertThat(view.score()).isEqualByComparingTo("0.5");
            assertThat(view.accepted()).isTrue();
            assertThat(view.createdAt()).isNotNull();
        });
    }

    @Test
    void reviewsAPendingDecisionOnlyOnce() {
        long ticketId = ticket();
        long reviewer = data.user("ADMIN", "revisor@maia.local", "x");
        Supplier<Long> pending = () -> decisionLog.record(new AgentDecisionRecord(ticketId, DecisionType.TRIAGE,
                "motivo", BigDecimal.ZERO, ReviewStatus.PENDING, Map.of("k", 1)));
        Long confirmed = inTx(pending);
        Long corrected = inTx(pending);

        assertThat(review.markReviewed(confirmed, ReviewStatus.CONFIRMED, reviewer, Instant.now(), null)).isTrue();
        assertThat(review.markReviewed(corrected, ReviewStatus.CORRECTED, reviewer, Instant.now(),
                Map.of("categoryId", 7))).isTrue();
        assertThat(review.markReviewed(confirmed, ReviewStatus.CORRECTED, reviewer, Instant.now(), null)).isFalse();

        assertThat(decisionQuery.findById(confirmed)).get().extracting("reviewStatus")
                .isEqualTo(ReviewStatus.CONFIRMED);
        assertThat(decisionQuery.findByTicketOrderByCreatedAt(ticketId)).hasSize(2);
        assertThat(jdbc.queryForObject("SELECT agent_decision_review_correction ->> 'categoryId' FROM agent_decision WHERE agent_decision_id = ?",
                String.class, corrected)).isEqualTo("7");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM agent_decision WHERE agent_decision_id = ? "
                + "AND agent_decision_review_correction IS NULL AND reviewed_by = ?", Long.class, confirmed, reviewer)).isEqualTo(1);
    }

    @Test
    void insertsAndUpdatesSettings() {
        assertThat(agentSettings.insertIfAbsent("PRUEBA", "1", "d")).isTrue();
        assertThat(agentSettings.insertIfAbsent("PRUEBA", "2", "d")).isFalse();
        assertThat(agentSettings.save("PRUEBA", "3", "d").value()).isEqualTo("3");
        assertThat(agentSettings.find("PRUEBA")).get().extracting("value").isEqualTo("3");
        jdbc.update("DELETE FROM agent_setting WHERE agent_setting_key = 'PRUEBA'");
    }
}
