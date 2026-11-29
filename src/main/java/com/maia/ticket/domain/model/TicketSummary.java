package com.maia.ticket.domain.model;

import java.time.Instant;

/** Fila de la lista de tickets para quien atiende o supervisa. */
public record TicketSummary(Long id, String code, String title, String status, String priority, Long categoryId,
                            String categoryName, String requesterName, Long technicianId, String technicianName,
                            boolean requiresReview, Instant resolutionDueAt, boolean atRisk, boolean breached,
                            Instant createdAt, Instant updatedAt) {
}
