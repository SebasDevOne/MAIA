package com.maia.agent.application.port.out;

import java.math.BigDecimal;
import java.util.List;

/**
 * Contrato con el servicio de IA (Tomas, Python via REST). Clasifica un ticket entre las categorias activas.
 * Si falla, expira o no responde, la implementacion lanza {@link LlmUnavailableException}.
 */
public interface LlmClientPort {

    TriageResult classify(TriageRequest request);

    record TriageRequest(Long ticketId, String title, String description, List<CategoryOption> categories) {

        public TriageRequest {
            categories = List.copyOf(categories);
        }
    }

    record CategoryOption(Long id, String name) {
    }

    /**
     * Respuesta cruda del LLM. No se valida al construirla: viene de un sistema externo y
     * el caso de uso decide que hacer si llega incompleta o fuera de rango.
     */
    record TriageResult(Long categoryId, Integer urgency, Integer impact, BigDecimal confidence, String justification) {
    }

    class LlmUnavailableException extends RuntimeException {

        public LlmUnavailableException(String message) {
            super(message);
        }

        public LlmUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
