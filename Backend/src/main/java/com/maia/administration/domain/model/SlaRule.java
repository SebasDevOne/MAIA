package com.maia.administration.domain.model;

/** Regla de SLA de una prioridad (sla_policy). Hay exactamente una por prioridad. */
public record SlaRule(
        Long id,
        Long priorityId,
        String priorityName,
        int responseMinutes,
        int resolutionMinutes,
        int alertThresholdPct,
        int escalationThresholdPct,
        int maxAutoReassignments
) {

    public SlaRule {
        if (priorityId == null) {
            throw new IllegalArgumentException("La prioridad es obligatoria");
        }
        if (responseMinutes <= 0) {
            throw new IllegalArgumentException("El tiempo de respuesta debe ser mayor a 0 minutos");
        }
        if (resolutionMinutes < responseMinutes) {
            throw new IllegalArgumentException(
                    "El tiempo de resolución no puede ser menor al tiempo de respuesta");
        }
        if (alertThresholdPct < 1 || alertThresholdPct > 100
                || escalationThresholdPct < 1 || escalationThresholdPct > 100) {
            throw new IllegalArgumentException("Los umbrales deben estar entre 1 y 100");
        }
        if (alertThresholdPct >= escalationThresholdPct) {
            throw new IllegalArgumentException(
                    "El umbral de alerta debe ser menor al umbral de escalamiento");
        }
        if (maxAutoReassignments < 0) {
            throw new IllegalArgumentException("El máximo de reasignaciones no puede ser negativo");
        }
    }
}
