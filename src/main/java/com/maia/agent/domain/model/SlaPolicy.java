package com.maia.agent.domain.model;

/** Politica de SLA de una prioridad (sla_policy). */
public record SlaPolicy(Long priorityId, int responseMinutes, int resolutionMinutes,
                        int escalationThresholdPct, int maxAutoReassignments) {
}
