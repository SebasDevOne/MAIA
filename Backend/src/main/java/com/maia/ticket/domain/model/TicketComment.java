package com.maia.ticket.domain.model;

import java.time.Instant;

public record TicketComment(Long id, Long authorId, String authorName, String authorRole, String content,
                            boolean internal, Instant createdAt) {
}
