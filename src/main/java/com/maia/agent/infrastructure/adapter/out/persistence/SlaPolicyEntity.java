package com.maia.agent.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** Politica de SLA de cada prioridad. */
@Entity
@Immutable
@Table(name = "sla_policy")
class SlaPolicyEntity {

    @Id
    @Column(name = "id")
    private Long id;

    @Column(name = "priority_id")
    private Long priorityId;

    @Column(name = "response_minutes")
    private Integer responseMinutes;

    @Column(name = "resolution_minutes")
    private Integer resolutionMinutes;

    @Column(name = "escalation_threshold_pct")
    private Short escalationThresholdPct;

    @Column(name = "max_auto_reassignments")
    private Short maxAutoReassignments;

    protected SlaPolicyEntity() {
    }

    Long getId() {
        return id;
    }

    Long getPriorityId() {
        return priorityId;
    }

    Integer getResponseMinutes() {
        return responseMinutes;
    }

    Integer getResolutionMinutes() {
        return resolutionMinutes;
    }

    Short getEscalationThresholdPct() {
        return escalationThresholdPct;
    }

    Short getMaxAutoReassignments() {
        return maxAutoReassignments;
    }
}
