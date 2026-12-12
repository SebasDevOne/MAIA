package com.maia.agent.infrastructure.config;

import com.maia.agent.application.service.ManualAssignmentService;
import com.maia.agent.application.exception.LlmUnavailableException;
import com.maia.agent.application.port.in.ReadAgentDecisionsUseCase;
import com.maia.agent.application.port.in.ReadAgentSettingsUseCase;
import com.maia.agent.application.port.in.ReviewAgentDecisionUseCase;
import com.maia.agent.application.port.in.SolutionSuggestionUseCase;
import com.maia.agent.application.port.in.TriageTicketUseCase;
import com.maia.agent.application.port.out.AgentMetricsPort;
import com.maia.agent.application.port.out.AgentSettingsPort;
import com.maia.agent.application.port.out.AssignmentPort;
import com.maia.agent.application.port.out.AtRiskTicketPort;
import com.maia.agent.application.port.out.ClassificationCatalogPort;
import com.maia.agent.application.port.out.CustomerFactorPort;
import com.maia.agent.application.port.out.DecisionLogPort;
import com.maia.agent.application.port.out.DecisionQueryPort;
import com.maia.agent.application.port.out.DecisionReviewPort;
import com.maia.agent.application.port.out.SolutionSearchPort;
import com.maia.agent.application.port.out.SuggestionPort;
import com.maia.agent.application.port.out.LlmClientPort;
import com.maia.agent.application.port.out.RevisionPolicyPort;
import com.maia.agent.application.port.out.SlaPolicyPort;
import com.maia.agent.application.port.out.StatusHistoryPort;
import com.maia.agent.application.port.out.StatusTransitionPort;
import com.maia.agent.application.port.out.TechnicianPort;
import com.maia.agent.application.port.out.TicketPort;
import com.maia.agent.application.port.out.TicketSlaPort;
import com.maia.agent.application.port.out.TriageRetryPort;
import com.maia.agent.application.port.out.UnitOfWorkPort;
import com.maia.agent.application.service.AgentSettingsService;
import com.maia.agent.application.service.AgentDecisionQueryService;
import com.maia.agent.application.service.AgentDecisionReviewService;
import com.maia.agent.application.service.SolutionSuggestionService;
import com.maia.agent.application.service.AgentStatusChanger;
import com.maia.agent.application.service.AutoAssignmentService;
import com.maia.agent.application.service.EscalationService;
import com.maia.agent.application.service.HandoffService;
import com.maia.agent.application.service.PostTriageAssignment;
import com.maia.agent.application.service.RecalculateSlaService;
import com.maia.agent.application.service.SlaPlanner;
import com.maia.agent.application.service.TechnicianAllocator;
import com.maia.agent.application.service.TriageRecoveryService;
import com.maia.agent.application.service.TriageService;
import com.maia.agent.infrastructure.adapter.out.llm.CircuitBreakerLlmClient;
import com.maia.agent.infrastructure.adapter.out.llm.MeteredLlmClient;
import com.maia.agent.infrastructure.adapter.out.llm.RestLlmClientAdapter;
import com.maia.agent.infrastructure.adapter.out.policy.ThresholdRevisionPolicyAdapter;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.micrometer.core.instrument.MeterRegistry;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Ensambla el modulo del agente. La capa de aplicacion es Java puro (sin anotaciones de Spring):
 * aqui se decide que adaptador implementa cada puerto.
 */
@Configuration
public class AgentApplicationConfig {

    @Bean
    AgentSettingsService agentSettingsService(AgentSettingsPort settingsPort, AgentProperties properties) {
        return new AgentSettingsService(settingsPort, properties.settingDefaults());
    }

    @Bean
    AgentDecisionQueryService agentDecisionQueryService(DecisionQueryPort queryPort) {
        return new AgentDecisionQueryService(queryPort);
    }

    /** HU-11: revision humana de decisiones del agente con baja confianza. */
    @Bean
    AgentDecisionReviewService agentDecisionReviewService(DecisionQueryPort queryPort, DecisionReviewPort reviewPort,
                                                          TicketPort ticketPort, ClassificationCatalogPort catalog,
                                                          SlaPlanner slaPlanner, UnitOfWorkPort unitOfWork,
                                                          Clock clock) {
        return new AgentDecisionReviewService(queryPort, reviewPort, ticketPort, catalog, slaPlanner, unitOfWork,
                clock);
    }

    /** HU-13: sugerencia de soluciones historicas basadas en FTS. */
    @Bean
    SolutionSuggestionService solutionSuggestionService(TicketPort ticketPort, SolutionSearchPort searchPort,
                                                        SuggestionPort suggestionPort,
                                                        ReadAgentSettingsUseCase settings, UnitOfWorkPort unitOfWork) {
        return new SolutionSuggestionService(ticketPort, searchPort, suggestionPort, settings, unitOfWork);
    }

    @Bean
    RevisionPolicyPort revisionPolicy(ReadAgentSettingsUseCase settings) {
        return new ThresholdRevisionPolicyAdapter(settings);
    }

    /** Circuit breaker del servicio de IA: solo cuentan como falla las indisponibilidades. */
    @Bean
    @ConditionalOnExpression("!'${maia.agent.llm.base-url:}'.isBlank()")
    CircuitBreaker llmCircuitBreaker(AgentProperties properties, MeterRegistry meterRegistry) {
        AgentProperties.CircuitBreaker cb = properties.llm().circuitBreaker();
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .failureRateThreshold(cb.failureRateThreshold())
                .slidingWindowSize(cb.slidingWindowSize())
                .minimumNumberOfCalls(cb.minimumNumberOfCalls())
                .waitDurationInOpenState(Duration.ofSeconds(cb.openStateSeconds()))
                .recordExceptions(LlmUnavailableException.class)
                .build();
        CircuitBreaker circuitBreaker = CircuitBreaker.of("maia-llm", config);
        MeteredLlmClient.registerCircuitStateGauge(circuitBreaker, meterRegistry);
        return circuitBreaker;
    }

    /** Cliente real del servicio de IA; solo existe si hay URL configurada. Si no, aplica el stub. */
    @Bean
    @ConditionalOnExpression("!'${maia.agent.llm.base-url:}'.isBlank()")
    LlmClientPort restLlmClient(AgentProperties properties, RestClient.Builder builder,
                                CircuitBreaker llmCircuitBreaker, MeterRegistry meterRegistry) {
        AgentProperties.Llm llm = properties.llm();
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(llm.connectTimeoutMs()))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(llm.readTimeoutMs()));
        RestClient.Builder clientBuilder = builder.clone()
                .baseUrl(llm.baseUrl())
                .requestFactory(requestFactory);
        if (llm.apiKey() != null && !llm.apiKey().isBlank()) {
            // Autenticacion servicio a servicio con el modulo de IA
            clientBuilder.defaultHeader("X-Api-Key", llm.apiKey());
        }
        // Metricas por fuera del circuito: tambien cuentan las llamadas que el circuito rechaza
        return new MeteredLlmClient(
                new CircuitBreakerLlmClient(new RestLlmClientAdapter(clientBuilder.build()), llmCircuitBreaker),
                meterRegistry);
    }

    @Bean
    AgentStatusChanger agentStatusChanger(StatusTransitionPort transitions, StatusHistoryPort history) {
        return new AgentStatusChanger(transitions, history);
    }

    @Bean
    SlaPlanner slaPlanner(SlaPolicyPort slaPolicies, TicketSlaPort ticketSla, ClassificationCatalogPort catalog,
                          AgentProperties properties) {
        return new SlaPlanner(slaPolicies, ticketSla, catalog, properties.triage().provisionalPriority());
    }

    @Bean
    TechnicianAllocator technicianAllocator(TechnicianPort technicians) {
        return new TechnicianAllocator(technicians);
    }

    /** HU-12: despues de un triage confiable se asigna por especialidad y carga. */
    @Bean
    AutoAssignmentService autoAssignmentService(TechnicianAllocator allocator, AssignmentPort assignments,
                                                DecisionLogPort decisionLog, AgentStatusChanger statusChanger,
                                                Clock clock) {
        return new AutoAssignmentService(allocator, assignments, decisionLog, statusChanger, clock);
    }

    @Bean
    ManualAssignmentService manualAssignmentService(TicketPort tickets, TechnicianPort technicians,
                                                    AssignmentPort assignments, StatusTransitionPort transitions,
                                                    StatusHistoryPort history, UnitOfWorkPort unitOfWork,
                                                    Clock clock) {
        return new ManualAssignmentService(tickets, technicians, assignments, transitions, history, unitOfWork, clock);
    }

    @Bean
    TriageService triageService(TicketPort tickets, ClassificationCatalogPort catalog,
                                CustomerFactorPort customerFactors, LlmClientPort llm,
                                RevisionPolicyPort revisionPolicy, DecisionLogPort decisionLog,
                                AgentStatusChanger statusChanger, SlaPlanner slaPlanner,
                                PostTriageAssignment postTriageAssignment, UnitOfWorkPort unitOfWork,
                                TriageRetryPort retries, ReadAgentSettingsUseCase settings, Clock clock,
                                AgentMetricsPort metrics) {
        return new TriageService(tickets, catalog, customerFactors, llm, revisionPolicy, decisionLog, statusChanger,
                slaPlanner, postTriageAssignment, unitOfWork, retries, settings, clock, metrics);
    }

    @Bean
    RecalculateSlaService recalculateSlaService(TicketPort tickets, SlaPlanner slaPlanner, UnitOfWorkPort unitOfWork) {
        return new RecalculateSlaService(tickets, slaPlanner, unitOfWork);
    }

    @Bean
    HandoffService handoffService(DecisionLogPort decisionLog, TicketSlaPort ticketSla) {
        return new HandoffService(decisionLog, ticketSla);
    }

    /** HU-15 + HU-16: barrido de tickets en riesgo. */
    @Bean
    EscalationService escalationService(AtRiskTicketPort atRiskTickets, TicketPort tickets, SlaPolicyPort slaPolicies,
                                        TicketSlaPort ticketSla, AssignmentPort assignments,
                                        TechnicianAllocator allocator, DecisionLogPort decisionLog,
                                        AgentStatusChanger statusChanger, HandoffService handoff,
                                        ReadAgentSettingsUseCase settings, UnitOfWorkPort unitOfWork, Clock clock,
                                        AgentProperties properties) {
        return new EscalationService(atRiskTickets, tickets, slaPolicies, ticketSla, assignments, allocator,
                decisionLog, statusChanger, handoff, settings, unitOfWork, clock, properties.escalation().batchSize());
    }

    @Bean
    TriageRecoveryService triageRecoveryService(TicketPort tickets, TriageTicketUseCase triage,
                                                ReadAgentSettingsUseCase settings, Clock clock,
                                                AgentProperties properties) {
        return new TriageRecoveryService(tickets, triage, settings, clock, properties.triage().recoveryBatchSize());
    }
}
