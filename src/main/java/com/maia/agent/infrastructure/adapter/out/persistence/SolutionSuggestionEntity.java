package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "solution_suggestion")
class SolutionSuggestionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "solution_suggestion_id")
    private Long id;

    @Column(name = "ticket_id", nullable = false, updatable = false)
    private Long ticketId;

    @Column(name = "article_id", updatable = false)
    private Long articleId;

    @Column(name = "similar_ticket_id", updatable = false)
    private Long similarTicketId;

    @Column(name = "solution_suggestion_similarity_score", precision = 5, scale = 4, updatable = false)
    private BigDecimal similarityScore;

    @Column(name = "solution_suggestion_accepted")
    private Boolean accepted;

    @Column(name = "solution_suggestion_created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SolutionSuggestionEntity() {
    }

    SolutionSuggestionEntity(Long ticketId, Long articleId, BigDecimal similarityScore, Instant createdAt) {
        this.ticketId = ticketId;
        this.articleId = articleId;
        this.similarityScore = similarityScore;
        this.createdAt = createdAt;
    }

    static SolutionSuggestionEntity ofSimilarTicket(Long ticketId, Long similarTicketId, BigDecimal score,
                                                    Instant createdAt) {
        SolutionSuggestionEntity entity = new SolutionSuggestionEntity(ticketId, null, score, createdAt);
        entity.similarTicketId = similarTicketId;
        return entity;
    }

    Long getId() {
        return id;
    }

    Long getTicketId() {
        return ticketId;
    }

    Long getArticleId() {
        return articleId;
    }

    BigDecimal getSimilarityScore() {
        return similarityScore;
    }

    Boolean getAccepted() {
        return accepted;
    }

    void setAccepted(Boolean accepted) {
        this.accepted = accepted;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
