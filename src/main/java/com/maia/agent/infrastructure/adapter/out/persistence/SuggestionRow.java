package com.maia.agent.infrastructure.adapter.out.persistence;

import java.math.BigDecimal;
import java.time.Instant;

/** Sugerencia junto con el titulo y el fragmento de su fuente. */
record SuggestionRow(Long id, Long ticketId, Long articleId, Long similarTicketId, String title, String snippet,
                     BigDecimal score, Boolean accepted, Instant createdAt) {
}
