package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.in.SolutionSuggestionUseCase.SuggestionView;
import com.maia.agent.application.port.out.SuggestionPort;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** HU-13: persistencia de sugerencias de solucion con join a solution_article para titulo y snippet. */
@Component
class JpaSuggestionAdapter implements SuggestionPort {

    private final SolutionSuggestionJpaRepository repository;
    private final Clock clock;

    JpaSuggestionAdapter(SolutionSuggestionJpaRepository repository, Clock clock) {
        this.repository = repository;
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
    public List<SuggestionView> findByTicket(Long ticketId) {
        return repository.findViewsByTicketId(ticketId).stream().map(JpaSuggestionAdapter::toView).toList();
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

    private static SuggestionView toView(SuggestionRow row) {
        return new SuggestionView(row.id(), row.ticketId(), row.articleId(), row.articleTitle(), row.articleSnippet(),
                row.score(), row.accepted(), row.createdAt());
    }
}
