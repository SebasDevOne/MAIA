package com.maia.agent.infrastructure.adapter.out.llm;

import com.maia.agent.application.port.out.LlmClientPort;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Cliente del servicio de IA de Tomas (Python). Contrato:
 * POST {base-url}/v1/triage  body = TriageRequest (JSON)  ->  200 TriageResult (JSON).
 * Cualquier error de red, timeout, respuesta no 2xx o cuerpo vacio se reporta como LLM no disponible.
 */
public class RestLlmClientAdapter implements LlmClientPort {

    static final String TRIAGE_PATH = "/v1/triage";

    private final RestClient restClient;

    public RestLlmClientAdapter(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public TriageResult classify(TriageRequest request) {
        try {
            TriageResult result = restClient.post()
                    .uri(TRIAGE_PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(TriageResult.class);
            if (result == null) {
                throw new LlmUnavailableException("El servicio de IA respondio sin cuerpo");
            }
            return result;
        } catch (RestClientException ex) {
            throw new LlmUnavailableException("Fallo la llamada al servicio de IA: " + ex.getMessage(), ex);
        }
    }
}
