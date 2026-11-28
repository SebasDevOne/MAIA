package com.maia.agent.infrastructure.adapter.out.persistence;

import java.math.BigDecimal;
import java.time.Instant;

/** Sugerencia junto con el titulo y el fragmento de su articulo. */
record SuggestionRow(Long id, Long ticketId, Long articleId, String articleTitle, String articleSnippet,
                     BigDecimal score, Boolean accepted, Instant createdAt) {
}
