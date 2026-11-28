package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.DynamicUpdate;

/**
 * Vista del agente sobre la tabla ticket: solo las columnas que lee o actualiza.
 * No inserta tickets (insertable = false) y @DynamicUpdate evita pisar columnas de otros modulos.
 */
@Entity
@Table(name = "ticket")
@DynamicUpdate
class TicketEntity {

    @Id
    private Long id;

    @Column(name = "status_id", nullable = false)
    private Long statusId;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "priority_id")
    private Long priorityId;

    @Column(name = "requester_id", insertable = false, updatable = false)
    private Long requesterId;

    @Column(name = "title", insertable = false, updatable = false)
    private String title;

    @Column(name = "description", insertable = false, updatable = false, columnDefinition = "text")
    private String description;

    @Column(name = "urgency")
    private Short urgency;

    @Column(name = "impact")
    private Short impact;

    @Column(name = "priority_score", precision = 5, scale = 2)
    private BigDecimal priorityScore;

    @Column(name = "required_support_level", nullable = false)
    private Short requiredSupportLevel;

    @Column(name = "auto_reassignment_count", nullable = false)
    private Short autoReassignmentCount;

    @Column(name = "requires_review", nullable = false)
    private boolean requiresReview;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "active", insertable = false, updatable = false)
    private boolean active;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected TicketEntity() {
    }

    Long getId() {
        return id;
    }

    Long getStatusId() {
        return statusId;
    }

    void setStatusId(Long statusId) {
        this.statusId = statusId;
    }

    Long getCategoryId() {
        return categoryId;
    }

    void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    Long getPriorityId() {
        return priorityId;
    }

    void setPriorityId(Long priorityId) {
        this.priorityId = priorityId;
    }

    String getTitle() {
        return title;
    }

    String getDescription() {
        return description;
    }

    Short getUrgency() {
        return urgency;
    }

    void setUrgency(Short urgency) {
        this.urgency = urgency;
    }

    Short getImpact() {
        return impact;
    }

    void setImpact(Short impact) {
        this.impact = impact;
    }

    BigDecimal getPriorityScore() {
        return priorityScore;
    }

    void setPriorityScore(BigDecimal priorityScore) {
        this.priorityScore = priorityScore;
    }

    Short getRequiredSupportLevel() {
        return requiredSupportLevel;
    }

    void setRequiredSupportLevel(Short requiredSupportLevel) {
        this.requiredSupportLevel = requiredSupportLevel;
    }

    Short getAutoReassignmentCount() {
        return autoReassignmentCount;
    }

    void setAutoReassignmentCount(Short autoReassignmentCount) {
        this.autoReassignmentCount = autoReassignmentCount;
    }

    boolean isRequiresReview() {
        return requiresReview;
    }

    void setRequiresReview(boolean requiresReview) {
        this.requiresReview = requiresReview;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    boolean isActive() {
        return active;
    }
}
