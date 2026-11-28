package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.in.SolutionSuggestionUseCase.SuggestionView;
import com.maia.agent.application.port.out.SuggestionPort;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** HU-13: persistencia de sugerencias de solucion con join a solution_article para titulo y snippet. */
@Component
class JpaSuggestionAdapter implements SuggestionPort {

    private static final String FIND_BY_TICKET = """
            SELECT s.id, s.ticket_id, s.article_id, a.title, left(a.content, 200),
                   s.similarity_score, s.accepted, s.created_at
              FROM solution_suggestion s
              JOIN solution_article a ON a.id = s.article_id
             WHERE s.ticket_id = :ticketId
             ORDER BY s.created_at ASC
            """;

    private final SolutionSuggestionJpaRepository repository;
    private final EntityManager entityManager;
    private final Clock clock;

    JpaSuggestionAdapter(SolutionSuggestionJpaRepository repository, EntityManager entityManager, Clock clock) {
        this.repository = repository;
        this.entityManager = entityManager;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Long saveArticleSuggestion(Long ticketId, Long articleId, BigDecimal score) {
        if (repository.existsByTicketIdAndArticleId(ticketId, articleId)) {
            return null;
        }
        SolutionSuggestionEntity entity = new SolutionSuggestionEntity(ticketId, articleId, score, clock.instant());
        return repository.saveAndFlush(entity).getId();
    }

    @Override
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<SuggestionView> findByTicket(Long ticketId) {
        Query query = entityManager.createNativeQuery(FIND_BY_TICKET)
                .setParameter("ticketId", ticketId);
        List<Object[]> rows = query.getResultList();
        return rows.stream().map(this::toView).toList();
    }

    @Override
    @Transactional
    public boolean respond(Long suggestionId, boolean accepted) {
        return repository.findById(suggestionId)
                .map(entity -> {
                    entity.setAccepted(accepted);
                    repository.save(entity);
                    return true;
                })
                .orElse(false);
    }

    private SuggestionView toView(Object[] row) {
        Instant createdAt = row[7] instanceof Instant inst ? inst
                : ((java.sql.Timestamp) row[7]).toInstant();
        return new SuggestionView(
                ((Number) row[0]).longValue(),
                ((Number) row[1]).longValue(),
                ((Number) row[2]).longValue(),
                (String) row[3],
                (String) row[4],
                row[5] instanceof BigDecimal bd ? bd : (row[5] != null ? new BigDecimal(row[5].toString()) : null),
                (Boolean) row[6],
                createdAt);
    }
}
