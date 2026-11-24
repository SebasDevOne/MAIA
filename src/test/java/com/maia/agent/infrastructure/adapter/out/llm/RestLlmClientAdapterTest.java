package com.maia.agent.infrastructure.adapter.out.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.maia.agent.application.port.out.LlmClientPort.CategoryOption;
import com.maia.agent.application.port.out.LlmClientPort.LlmUnavailableException;
import com.maia.agent.application.port.out.LlmClientPort.TriageRequest;
import com.maia.agent.application.port.out.LlmClientPort.TriageResult;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class RestLlmClientAdapterTest {

    private MockRestServiceServer server;
    private RestLlmClientAdapter adapter;

    private final TriageRequest request = new TriageRequest(5L, "VPN caida", "No conecta la VPN",
            List.of(new CategoryOption(2L, "Redes")));

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://ia.local");
        server = MockRestServiceServer.bindTo(builder).build();
        adapter = new RestLlmClientAdapter(builder.build());
    }

    @Test
    void postsRequestAndMapsResponse() {
        server.expect(requestTo("http://ia.local/v1/triage"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"ticketId":5,"title":"VPN caida","description":"No conecta la VPN",
                         "categories":[{"id":2,"name":"Redes"}]}"""))
                .andRespond(withSuccess("""
                        {"categoryId":2,"urgency":4,"impact":3,"confidence":0.93,"justification":"Falla de red"}""",
                        MediaType.APPLICATION_JSON));

        TriageResult result = adapter.classify(request);

        assertThat(result).isEqualTo(new TriageResult(2L, 4, 3, new BigDecimal("0.93"), "Falla de red"));
        server.verify();
    }

    @Test
    void serverErrorIsReportedAsUnavailable() {
        server.expect(requestTo("http://ia.local/v1/triage")).andRespond(withServerError());

        assertThatThrownBy(() -> adapter.classify(request)).isInstanceOf(LlmUnavailableException.class);
    }

    @Test
    void emptyBodyIsReportedAsUnavailable() {
        server.expect(requestTo("http://ia.local/v1/triage")).andRespond(withSuccess());

        assertThatThrownBy(() -> adapter.classify(request)).isInstanceOf(LlmUnavailableException.class);
    }
}
