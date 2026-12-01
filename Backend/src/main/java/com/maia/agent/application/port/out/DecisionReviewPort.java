package com.maia.agent.application.port.out;

import com.maia.agent.domain.model.ReviewStatus;
import java.time.Instant;
import java.util.Map;

/** Actualiza los campos de revision de una decision del agente. */
public interface DecisionReviewPort {

    /**
     * Marca una decision como revisada solo si su estado actual es PENDING.
     *
     * @return true si la fila fue actualizada (estaba PENDING), false si no.
     */
    boolean markReviewed(Long decisionId, ReviewStatus newStatus, Long reviewerId, Instant reviewedAt,
                         Map<String, Object> correction);
}
