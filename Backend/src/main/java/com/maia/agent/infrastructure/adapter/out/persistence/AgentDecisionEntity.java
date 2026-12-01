package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.domain.model.DecisionType;
import com.maia.agent.domain.model.ReviewStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Decision del agente. Lo que decidio no se modifica; despues solo cambian los campos de revision. */
@Entity
@Table(name = "agent_decision")
class AgentDecisionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "agent_decision_id")
    private Long id;

    @Column(name = "ticket_id", nullable = false, updatable = false)
    private Long ticketId;

    @Enumerated(EnumType.STRING)
    @Column(name = "agent_decision_type", nullable = false, length = 20, updatable = false)
    private DecisionType type;

    @Column(name = "agent_decision_justification", nullable = false, updatable = false, columnDefinition = "text")
    private String justification;

    @Column(name = "agent_decision_confidence", nullable = false, precision = 4, scale = 3, updatable = false)
    private BigDecimal confidence;

    @Enumerated(EnumType.STRING)
    @Column(name = "agent_decision_review_status", nullable = false, length = 20)
    private ReviewStatus reviewStatus;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "agent_decision_payload", nullable = false, updatable = false, columnDefinition = "jsonb")
    private Map<String, Object> payload;

    @Column(name = "agent_decision_created_at", nullable = false, updatable = false)
    private Instant createdAt;

    // Campos de la revision humana: nacen nulos y solo los escribe la consulta de revision
    @Column(name = "reviewed_by", insertable = false)
    private Long reviewedBy;

    @Column(name = "agent_decision_reviewed_at", insertable = false)
    private Instant reviewedAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "agent_decision_review_correction", insertable = false, columnDefinition = "jsonb")
    private Map<String, Object> reviewCorrection;

    protected AgentDecisionEntity() {
    }

    AgentDecisionEntity(Long ticketId, DecisionType type, String justification, BigDecimal confidence,
                        ReviewStatus reviewStatus, Map<String, Object> payload, Instant createdAt) {
        this.ticketId = ticketId;
        this.type = type;
        this.justification = justification;
        this.confidence = confidence;
        this.reviewStatus = reviewStatus;
        this.payload = payload;
        this.createdAt = createdAt;
    }

    Long getId() {
        return id;
    }

    Long getTicketId() {
        return ticketId;
    }

    DecisionType getType() {
        return type;
    }

    String getJustification() {
        return justification;
    }

    BigDecimal getConfidence() {
        return confidence;
    }

    ReviewStatus getReviewStatus() {
        return reviewStatus;
    }

    Map<String, Object> getPayload() {
        return payload;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
