package com.maia.agent.application.service;

import com.maia.agent.application.port.out.LlmClientPort.TriageResult;
import com.maia.agent.domain.model.Category;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Verifica que la respuesta del LLM sea utilizable. Una respuesta invalida se trata igual que un fallo. */
final class TriageResultValidator {

    private TriageResultValidator() {
    }

    /** Devuelve el motivo del rechazo, o vacio si la respuesta es valida. */
    static Optional<String> problemWith(TriageResult result, List<Category> activeCategories) {
        if (result == null) {
            return Optional.of("el LLM no devolvio resultado");
        }
        if (result.categoryId() == null
                || activeCategories.stream().noneMatch(c -> c.id().equals(result.categoryId()))) {
            return Optional.of("la categoria " + result.categoryId() + " no es una categoria activa");
        }
        if (!inScale(result.urgency())) {
            return Optional.of("urgencia fuera de la escala 1-5: " + result.urgency());
        }
        if (!inScale(result.impact())) {
            return Optional.of("impacto fuera de la escala 1-5: " + result.impact());
        }
        BigDecimal confidence = result.confidence();
        if (confidence == null || confidence.signum() < 0 || confidence.compareTo(BigDecimal.ONE) > 0) {
            return Optional.of("confianza fuera del rango 0-1: " + confidence);
        }
        return Optional.empty();
    }

    private static boolean inScale(Integer value) {
        return value != null && value >= 1 && value <= 5;
    }
}
