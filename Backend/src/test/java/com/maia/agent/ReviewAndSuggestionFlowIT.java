package com.maia.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.maia.agent.application.exception.DecisionNotPendingException;
import com.maia.agent.application.exception.InvalidReviewException;
import com.maia.agent.application.port.in.ManageAgentSettingsUseCase;
import com.maia.agent.application.port.in.ReviewAgentDecisionUseCase;
import com.maia.agent.application.port.in.SolutionSuggestionUseCase;
import com.maia.agent.support.AbstractAgentIT;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** HU-11 y HU-13 de punta a punta contra Postgres real. */
class ReviewAndSuggestionFlowIT extends AbstractAgentIT {

    @Autowired
    private ReviewAgentDecisionUseCase review;
    @Autowired
    private SolutionSuggestionUseCase suggestions;
    @Autowired
    private ManageAgentSettingsUseCase manageSettings;

    private long ticketInReview(Instant createdAt) {
        long ticket = data.newTicket(data.requester(data.customer("C" + System.nanoTime(), null)),
                "Falla de la vpn", createdAt);
        jdbc.update("""
                UPDATE ticket SET ticket_requires_review = true,
                       category_id = COALESCE((SELECT min(category_id) FROM category), category_id),
                       priority_id = (SELECT priority_id FROM priority WHERE priority_name = 'MEDIUM')
                WHERE ticket_id = ?
                """, ticket);
        return ticket;
    }

    private long classifiedTicketInReview() {
        data.category("Base" + System.nanoTime(), 1);
        return ticketInReview(Instant.now());
    }

    private long pendingDecision(long ticketId) {
        return jdbc.queryForObject("""
                INSERT INTO agent_decision (ticket_id, agent_decision_type, agent_decision_justification, agent_decision_confidence, agent_decision_review_status)
                VALUES (?, 'TRIAGE', 'm', 0, 'PENDING') RETURNING agent_decision_id
                """, Long.class, ticketId);
    }

    private long reviewer() {
        return data.user("ADMIN", "r" + System.nanoTime() + "@maia.local", "x");
    }

    private boolean requiresReview(long ticket) {
        return jdbc.queryForObject("SELECT ticket_requires_review FROM ticket WHERE ticket_id = ?", Boolean.class, ticket);
    }

    private long priority(String name) {
        return jdbc.queryForObject("SELECT priority_id FROM priority WHERE priority_name = ?", Long.class, name);
    }

    @Test
    void correctionRecalculatesSupportLevelAndSla() {
        Instant createdAt = Instant.parse("2026-11-28T10:00:00Z");
        long ticket = ticketInReview(createdAt);
        long category = data.category("Servidores", 3);

        review.correct(pendingDecision(ticket), reviewer(), category, priority("CRITICAL"));

        assertThat(jdbc.queryForObject("SELECT ticket_required_support_level FROM ticket WHERE ticket_id = ?", Integer.class,
                ticket)).isEqualTo(3);
        Instant due = jdbc.queryForObject("SELECT ticket_sla_resolution_due_at FROM ticket_sla WHERE ticket_id = ?",
                java.sql.Timestamp.class, ticket).toInstant();
        assertThat(Duration.between(createdAt, due)).isEqualTo(Duration.ofMinutes(240));
        assertThat(requiresReview(ticket)).isFalse();
    }

    @Test
    void invalidCategoryOrPriorityIsRejectedWithoutChanges() {
        long ticket = ticketInReview(Instant.now());
        long decision = pendingDecision(ticket);
        long reviewer = reviewer();
        long category = data.category("Redes", 1);

        assertThatThrownBy(() -> review.correct(decision, reviewer, 9999L, null))
                .isInstanceOf(InvalidReviewException.class);
        assertThatThrownBy(() -> review.correct(decision, reviewer, category, 9999L))
                .isInstanceOf(InvalidReviewException.class);
        assertThat(requiresReview(ticket)).isTrue();
        assertThat(jdbc.queryForObject("SELECT agent_decision_review_status FROM agent_decision WHERE agent_decision_id = ?", String.class,
                decision)).isEqualTo("PENDING");
    }

    @Test
    void ticketStaysInReviewWhileAnotherDecisionIsPending() {
        long ticket = classifiedTicketInReview();
        long first = pendingDecision(ticket);
        long second = pendingDecision(ticket);

        review.confirm(first, reviewer());
        assertThat(requiresReview(ticket)).isTrue();

        review.confirm(second, reviewer());
        assertThat(requiresReview(ticket)).isFalse();
    }

    @Test
    void simultaneousReviewsOfTheSameDecisionApplyOnlyOne() {
        for (int round = 0; round < 5; round++) {
            long ticket = classifiedTicketInReview();
            long decision = pendingDecision(ticket);
            long reviewer = reviewer();
            List<CompletableFuture<Void>> attempts = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                attempts.add(CompletableFuture.runAsync(() -> review.confirm(decision, reviewer)));
            }

            long accepted = attempts.stream().filter(attempt -> {
                try {
                    attempt.join();
                    return true;
                } catch (RuntimeException ex) {
                    assertThat(ex.getCause()).isInstanceOf(DecisionNotPendingException.class);
                    return false;
                }
            }).count();

            assertThat(accepted).isEqualTo(1);
        }
    }

    @Test
    void suggestionsRespectTheConfiguredMinimumAndMaximum() {
        long ticket = ticketInReview(Instant.now());
        long category = data.category("Redes", 1);
        long author = reviewer();
        for (int i = 0; i < 3; i++) {
            jdbc.update("INSERT INTO solution_article (category_id, created_by, solution_article_title, solution_article_content) VALUES (?, ?, ?, ?)",
                    category, author, "Falla de la vpn " + i, "Reiniciar la vpn");
        }

        manageSettings.update("SIMILARITY_MIN_SCORE", "1");
        assertThat(suggestions.generateForTicket(ticket)).isEmpty();

        // Con los valores por defecto un articulo relacionado si se sugiere
        manageSettings.update("SIMILARITY_MIN_SCORE", "0.01");
        manageSettings.update("SUGGESTIONS_MAX", "2");
        assertThat(suggestions.generateForTicket(ticket)).hasSize(2)
                .allSatisfy(s -> System.out.println("PUNTAJE " + s.score()));
    }
}
