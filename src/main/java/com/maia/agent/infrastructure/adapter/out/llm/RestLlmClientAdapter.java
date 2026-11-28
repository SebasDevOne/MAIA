package com.maia.agent.infrastructure.adapter.out.llm;

import com.maia.agent.application.exception.LlmInvalidResponseException;
import com.maia.agent.application.exception.LlmUnavailableException;
import com.maia.agent.application.port.out.LlmClientPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Cliente del servicio de IA de Tomas (Python). Contrato:
 * POST {base-url}/v1/triage  body = TriageRequest (JSON)  ->  200 TriageResult (JSON).
 * <p>
 * Red caida, timeout, 5xx, 408 y 429 se reportan como "no disponible" (se reintenta).
 * Cualquier otro 4xx, un cuerpo vacio o un JSON ilegible se reportan como "respuesta invalida" (a revision).
 */
public class RestLlmClientAdapter implements LlmClientPort {

    static final String TRIAGE_PATH = "/v1/triage";

    private final RestClient restClient;

    public RestLlmClientAdapter(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public TriageResult classify(TriageRequest request) {
        TriageResult result;
        try {
            result = restClient.post()
                    .uri(TRIAGE_PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(TriageResult.class);
        } catch (ResourceAccessException ex) {
            throw new LlmUnavailableException("No se pudo contactar el servicio de IA: " + ex.getMessage(), ex);
        } catch (RestClientResponseException ex) {
            throw byStatus(ex);
        } catch (RestClientException ex) {
            // El servicio respondio 2xx pero el cuerpo no se pudo leer como TriageResult
            throw new LlmInvalidResponseException("Respuesta ilegible del servicio de IA: " + ex.getMessage(), ex);
        }
        if (result == null) {
            throw new LlmInvalidResponseException("El servicio de IA respondio sin cuerpo");
        }
        return result;
    }

    private static RuntimeException byStatus(RestClientResponseException ex) {
        HttpStatusCode status = ex.getStatusCode();
        String message = "El servicio de IA respondio " + status.value();
        if (isTransient(status)) {
            return new LlmUnavailableException(message, ex);
        }
        return new LlmInvalidResponseException(message, ex);
    }

    private static boolean isTransient(HttpStatusCode status) {
        return status.is5xxServerError()
                || status.value() == HttpStatus.REQUEST_TIMEOUT.value()
                || status.value() == HttpStatus.TOO_MANY_REQUESTS.value();
    }
}
