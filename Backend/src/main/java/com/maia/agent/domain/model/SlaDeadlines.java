package com.maia.agent.domain.model;

import java.time.Duration;
import java.time.Instant;

/** Vencimientos del SLA: se cuentan desde la creacion del ticket, que es cuando el cliente empezo a esperar. */
public record SlaDeadlines(Instant responseDueAt, Instant resolutionDueAt) {

    public static SlaDeadlines from(Instant ticketCreatedAt, SlaPolicy policy) {
        return new SlaDeadlines(
                ticketCreatedAt.plus(Duration.ofMinutes(policy.responseMinutes())),
                ticketCreatedAt.plus(Duration.ofMinutes(policy.resolutionMinutes())));
    }
}
