package com.maia.agent.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/**
 * Vista del ticket con lo que el agente lee y modifica. Las reglas sobre que transicion de estado es valida
 * viven en la base (ticket_status_transition); el caso de uso las verifica antes de llamar a moveTo.
 */
public class AgentTicket {

    public static final int MAX_SUPPORT_LEVEL = 3;

    private final Long id;
    private final String title;
    private final String description;
    private final boolean active;
    private final Instant createdAt;
    private TicketStatus status;
    private Long categoryId;
    private Integer urgency;
    private Integer impact;
    private BigDecimal priorityScore;
    private Long priorityId;
    private int requiredSupportLevel;
    private int autoReassignmentCount;
    private boolean requiresReview;

    public AgentTicket(Long id, String title, String description, boolean active, Instant createdAt,
                       TicketStatus status, Long categoryId, Integer urgency, Integer impact,
                       BigDecimal priorityScore, Long priorityId, int requiredSupportLevel,
                       int autoReassignmentCount, boolean requiresReview) {
        this.id = Objects.requireNonNull(id, "id");
        this.title = title;
        this.description = description;
        this.active = active;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.status = Objects.requireNonNull(status, "status");
        this.categoryId = categoryId;
        this.urgency = urgency;
        this.impact = impact;
        this.priorityScore = priorityScore;
        this.priorityId = priorityId;
        this.requiredSupportLevel = requiredSupportLevel;
        this.autoReassignmentCount = autoReassignmentCount;
        this.requiresReview = requiresReview;
    }

    /** Idempotencia de HU-10: solo un ticket activo en NEW se clasifica. */
    public boolean isAwaitingTriage() {
        return active && status == TicketStatus.NEW;
    }

    public void applyClassification(Category category, int urgency, int impact, BigDecimal score,
                                    PriorityRange priority) {
        this.categoryId = category.id();
        this.urgency = urgency;
        this.impact = impact;
        this.priorityScore = score;
        this.priorityId = priority.id();
        this.requiredSupportLevel = category.minSupportLevel();
    }

    public void flagForReview() {
        this.requiresReview = true;
    }

    public void clearReviewFlag() {
        this.requiresReview = false;
    }

    /**
     * Aplica la categoria y la prioridad que fijo un humano. Si la categoria cambia, tambien cambia el nivel de
     * soporte que exige el ticket. La marca de revision se quita aparte: pueden quedar otras decisiones pendientes.
     */
    public void applyReviewCorrection(Category category, Long newPriorityId) {
        if (!category.id().equals(this.categoryId)) {
            this.categoryId = category.id();
            this.requiredSupportLevel = category.minSupportLevel();
        }
        if (newPriorityId != null) {
            this.priorityId = newPriorityId;
        }
    }

    /** Sin categoria y prioridad no se puede asignar ni calcular su SLA. */
    public boolean isClassified() {
        return categoryId != null && priorityId != null;
    }

    public boolean canEscalateSupportLevel() {
        return requiredSupportLevel < MAX_SUPPORT_LEVEL;
    }

    public void escalateSupportLevel() {
        if (!canEscalateSupportLevel()) {
            throw new IllegalStateException("El ticket " + id + " ya exige el nivel maximo de soporte");
        }
        requiredSupportLevel++;
    }

    public void registerAutoReassignment() {
        autoReassignmentCount++;
    }

    public void moveTo(TicketStatus target) {
        this.status = Objects.requireNonNull(target, "target");
    }

    public Long id() {
        return id;
    }

    public String title() {
        return title;
    }

    public String description() {
        return description;
    }

    public boolean active() {
        return active;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public TicketStatus status() {
        return status;
    }

    public Long categoryId() {
        return categoryId;
    }

    public Integer urgency() {
        return urgency;
    }

    public Integer impact() {
        return impact;
    }

    public BigDecimal priorityScore() {
        return priorityScore;
    }

    public Long priorityId() {
        return priorityId;
    }

    public int requiredSupportLevel() {
        return requiredSupportLevel;
    }

    public int autoReassignmentCount() {
        return autoReassignmentCount;
    }

    public boolean requiresReview() {
        return requiresReview;
    }
}
