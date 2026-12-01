package com.maia.ticket.domain.model;

import java.time.Instant;

/** Un ticket completo tal como lo ve quien tiene acceso a el. technician y sla pueden ser nulos. */
public record TicketDetail(Long id, String code, String title, String description, String status, Long priorityId,
                           String priority, Long categoryId, String categoryName, Requester requester,
                           Technician technician, String solution, boolean requiresReview, Sla sla,
                           Instant createdAt, Instant updatedAt, Instant resolvedAt, Instant closedAt) {

    public record Requester(Long id, String fullName, String email, Long customerId, String customerName) {
    }

    public record Technician(Long id, String fullName) {
    }

    public record Sla(Instant responseDueAt, Instant resolutionDueAt, Instant firstResponseAt, boolean atRisk,
                      boolean breached) {
    }
}
