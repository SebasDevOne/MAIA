package com.maia.agent.application.port.in;

import com.maia.agent.domain.model.DecisionType;
import com.maia.shared.web.PageParams;
import com.maia.shared.web.Paged;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

/** HU-11: decisiones que esperan revision humana, de la mas antigua a la mas reciente. */
public interface ListPendingReviewsUseCase {

    Paged<PendingReview> findPending(PageParams page);

    record PendingReview(Long id, Long ticketId, String ticketCode, String ticketTitle, String ticketStatus,
                         DecisionType type, String justification, BigDecimal confidence, String reviewStatus,
                         Map<String, Object> payload, Instant createdAt) {
    }
}
