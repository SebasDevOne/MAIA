package com.maia.agent.domain.model;

/**
 * HU-16: el agente deja de reasignar por su cuenta cuando el ticket ya alcanzo
 * sla_policy.max_auto_reassignments de su prioridad. A partir de ahi decide un humano.
 */
public final class ReassignmentLimitPolicy {

    private ReassignmentLimitPolicy() {
    }

    public static boolean isReached(int autoReassignmentCount, int maxAutoReassignments) {
        return autoReassignmentCount >= maxAutoReassignments;
    }
}
