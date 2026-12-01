package com.maia.agent.application.port.out;

import com.maia.agent.application.exception.LlmInvalidResponseException;
import com.maia.agent.application.exception.LlmUnavailableException;
import java.math.BigDecimal;
import java.util.List;

/**
 * Contrato con el servicio de IA (Tomas, Python via REST). Clasifica un ticket entre las categorias activas.
 * La implementacion distingue dos tipos de falla, porque el agente reacciona distinto a cada una:
 * <ul>
 *   <li>{@link LlmUnavailableException}: el servicio no respondio (caida, timeout, 5xx, circuito abierto).
 *       Es transitoria: el ticket sigue en NEW y se reintenta mas tarde.</li>
 *   <li>{@link LlmInvalidResponseException}: el servicio respondio, pero no se puede usar (cuerpo vacio,
 *       JSON ilegible, 4xx). Reintentar no ayuda: el ticket pasa a revision humana.</li>
 * </ul>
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
}
