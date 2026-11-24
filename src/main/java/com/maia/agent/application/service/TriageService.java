package com.maia.agent.application.service;

import com.maia.agent.application.port.in.ReadAgentSettingsUseCase;
import com.maia.agent.application.port.in.TriageTicketUseCase;
import com.maia.agent.application.port.out.AgentMetricsPort;
import com.maia.agent.application.port.out.AgentMetricsPort.TriageOutcome;
import com.maia.agent.application.port.out.ClassificationCatalogPort;
import com.maia.agent.application.port.out.CustomerFactorPort;
import com.maia.agent.application.port.out.DecisionLogPort;
import com.maia.agent.application.port.out.DecisionLogPort.AgentDecisionRecord;
import com.maia.agent.application.port.out.LlmClientPort;
import com.maia.agent.application.port.out.LlmClientPort.CategoryOption;
import com.maia.agent.application.port.out.LlmClientPort.LlmUnavailableException;
import com.maia.agent.application.port.out.LlmClientPort.TriageRequest;
import com.maia.agent.application.port.out.LlmClientPort.TriageResult;
import com.maia.agent.application.port.out.RevisionPolicyPort;
import com.maia.agent.application.port.out.TicketPort;
import com.maia.agent.application.port.out.TriageRetryPort;
import com.maia.agent.application.port.out.UnitOfWorkPort;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.Category;
import com.maia.agent.domain.model.CustomerFactor;
import com.maia.agent.domain.model.DecisionType;
import com.maia.agent.domain.model.PriorityCalculator;
import com.maia.agent.domain.model.PriorityRange;
import com.maia.agent.domain.model.ReviewStatus;
import com.maia.agent.domain.model.TicketStatus;
import com.maia.agent.domain.model.TriageRetryPolicy;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * HU-10 en dos fases para no tener una transaccion abierta mientras responde el LLM:
 * <ol>
 *   <li>Lectura corta del ticket y llamada al LLM, sin transaccion.</li>
 *   <li>Una transaccion corta que verifica de nuevo que el ticket siga en NEW (idempotencia + @Version) y
 *       registra juntos la decision, el cambio a IN_TRIAGE con su historial, el SLA y la asignacion.</li>
 * </ol>
 * Si la fase 2 falla, nada se confirma: el ticket sigue en NEW (nunca en IN_TRIAGE sin decision) y la
 * recuperacion lo retoma. Cada fila del historial tiene autor: la decision que la causo.
 * <p>
 * Si el servicio de IA no responde, el ticket tambien sigue en NEW: se registra el intento y la recuperacion
 * lo reintenta con espera creciente. Solo al agotar los intentos pasa a revision humana. Una respuesta
 * invalida, en cambio, va a revision de inmediato, porque reintentar no la arregla.
 */
public class TriageService implements TriageTicketUseCase {

    private static final Logger log = LoggerFactory.getLogger(TriageService.class);
    private static final String NO_LLM_JUSTIFICATION = "(el LLM no dio justificacion)";

    private final TicketPort tickets;
    private final ClassificationCatalogPort catalog;
    private final CustomerFactorPort customerFactors;
    private final LlmClientPort llm;
    private final RevisionPolicyPort revisionPolicy;
    private final DecisionLogPort decisionLog;
    private final AgentStatusChanger statusChanger;
    private final SlaPlanner slaPlanner;
    private final PostTriageAssignment assignment;
    private final UnitOfWorkPort unitOfWork;
    private final TriageRetryPort retries;
    private final ReadAgentSettingsUseCase settings;
    private final Clock clock;
    private final AgentMetricsPort metrics;

    public TriageService(TicketPort tickets, ClassificationCatalogPort catalog, CustomerFactorPort customerFactors,
                         LlmClientPort llm, RevisionPolicyPort revisionPolicy, DecisionLogPort decisionLog,
                         AgentStatusChanger statusChanger, SlaPlanner slaPlanner, PostTriageAssignment assignment,
                         UnitOfWorkPort unitOfWork, TriageRetryPort retries, ReadAgentSettingsUseCase settings,
                         Clock clock, AgentMetricsPort metrics) {
        this.tickets = tickets;
        this.catalog = catalog;
        this.customerFactors = customerFactors;
        this.llm = llm;
        this.revisionPolicy = revisionPolicy;
        this.decisionLog = decisionLog;
        this.statusChanger = statusChanger;
        this.slaPlanner = slaPlanner;
        this.assignment = assignment;
        this.unitOfWork = unitOfWork;
        this.retries = retries;
        this.settings = settings;
        this.clock = clock;
        this.metrics = metrics;
    }

    @Override
    public void triage(Long ticketId) {
        // Fase 1: lectura y LLM fuera de la transaccion de escritura
        Optional<TriageRequest> request = unitOfWork.inTransaction(() -> tickets.findById(ticketId)
                .filter(AgentTicket::isAwaitingTriage)
                .map(ticket -> new TriageRequest(ticket.id(), ticket.title(), ticket.description(),
                        catalog.findActiveCategories().stream()
                                .map(c -> new CategoryOption(c.id(), c.name()))
                                .toList())));
        if (request.isEmpty()) {
            log.debug("Ticket {} no esta en NEW; el triage no hace nada", ticketId);
            return;
        }
        LlmOutcome outcome = callLlm(request.get());

        // Fase 2: transaccion corta; ante conflicto de version se reintenta una vez
        AtomicReference<Optional<TriageOutcome>> result = new AtomicReference<>(Optional.empty());
        boolean done = ConflictRetry.runWithSingleRetry("Triage", ticketId,
                () -> unitOfWork.inTransaction(() -> {
                    result.set(applyOutcome(ticketId, outcome));
                    return true;
                }));
        if (done) {
            // Ya confirmado: la metrica no cuenta lo que se revirtio
            result.get().ifPresent(metrics::triageFinished);
        }
    }

    private LlmOutcome callLlm(TriageRequest request) {
        try {
            return LlmOutcome.answered(llm.classify(request));
        } catch (LlmUnavailableException ex) {
            log.warn("El servicio de IA no respondio para el ticket {}: {}", request.ticketId(), ex.getMessage());
            return LlmOutcome.unavailable(ex.getMessage());
        } catch (RuntimeException ex) {
            // Respuesta inutilizable = confianza 0: el ticket va a revision humana
            log.warn("El LLM dio una respuesta invalida para el ticket {}: {}", request.ticketId(), ex.getMessage());
            return LlmOutcome.invalid(ex.getMessage());
        }
    }

    /** Vacio si otro trabajador ya tomo el ticket. */
    private Optional<TriageOutcome> applyOutcome(Long ticketId, LlmOutcome outcome) {
        Optional<AgentTicket> found = tickets.findById(ticketId).filter(AgentTicket::isAwaitingTriage);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        AgentTicket ticket = found.get();
        CustomerFactor factor = customerFactors.findForTicket(ticketId);
        List<Category> categories = catalog.findActiveCategories();

        if (outcome.unavailable()) {
            Optional<String> exhausted = registerUnavailable(ticketId, outcome.failure());
            if (exhausted.isEmpty()) {
                return Optional.of(TriageOutcome.RETRY_SCHEDULED);   // sigue en NEW: la recuperacion lo reintenta
            }
            sendToReviewWithoutClassification(ticket, factor, exhausted.get());
            tickets.save(ticket);
            return Optional.of(TriageOutcome.RETRIES_EXHAUSTED);
        }

        Optional<String> problem = outcome.failure() != null
                ? Optional.of("el LLM dio una respuesta invalida (" + outcome.failure() + ")")
                : TriageResultValidator.problemWith(outcome.result(), categories);

        TriageOutcome result;
        if (problem.isPresent()) {
            sendToReviewWithoutClassification(ticket, factor, problem.get());
            result = TriageOutcome.INVALID_RESPONSE;
        } else {
            result = applyClassification(ticket, factor, outcome.result(), categories);
        }
        tickets.save(ticket);
        return Optional.of(result);
    }

    /** Registra el intento fallido; devuelve el motivo si ya no quedan intentos. */
    private Optional<String> registerUnavailable(Long ticketId, String error) {
        Instant now = clock.instant();
        int attempts = retries.failedAttempts(ticketId) + 1;
        int maxAttempts = settings.triageMaxAttempts();
        boolean exhausted = TriageRetryPolicy.isExhausted(attempts, maxAttempts);
        Instant next = exhausted ? now : TriageRetryPolicy.nextAttemptAt(now, settings.triageRecoveryAge(), attempts);
        retries.recordFailedAttempt(ticketId, attempts, next, error, now);
        if (exhausted) {
            return Optional.of("el servicio de IA no respondio en " + attempts + " intento(s) (ultimo error: "
                    + error + ")");
        }
        log.info("Triage del ticket {} pospuesto: intento {}/{}, siguiente a las {}", ticketId, attempts,
                maxAttempts, next);
        return Optional.empty();
    }

    private TriageOutcome applyClassification(AgentTicket ticket, CustomerFactor factor, TriageResult result,
                                              List<Category> categories) {
        Category category = categories.stream().filter(c -> c.id().equals(result.categoryId())).findFirst()
                .orElseThrow();
        BigDecimal score = PriorityCalculator.score(result.urgency(), result.impact(), factor);
        PriorityRange priority = PriorityCalculator.resolve(score, catalog.findPriorityRanges());
        ticket.applyClassification(category, result.urgency(), result.impact(), score, priority);

        boolean needsReview = revisionPolicy.needsReview(result.confidence());
        if (needsReview) {
            ticket.flagForReview();
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("source", "LLM");
        payload.put("categoryId", category.id());
        payload.put("categoryName", category.name());
        payload.put("urgency", result.urgency());
        payload.put("impact", result.impact());
        payload.put("customerType", factor.customerTypeName());
        payload.put("factor", factor.value());
        payload.put("score", score);
        payload.put("priorityId", priority.id());
        payload.put("priorityName", priority.name());
        payload.put("requiredSupportLevel", category.minSupportLevel());
        payload.put("requiresReview", needsReview);

        String justification = justificationOf(result) + " | Categoria: " + category.name()
                + ". Puntaje: urgencia " + result.urgency() + " x impacto " + result.impact()
                + " x factor " + factor.value().toPlainString() + " = " + score.toPlainString()
                + " -> prioridad " + priority.name() + ". " + factor.describe() + "."
                + (needsReview ? " Confianza " + result.confidence().toPlainString()
                + " por debajo del umbral: requiere revision humana." : "");

        Long decisionId = decisionLog.record(new AgentDecisionRecord(ticket.id(), DecisionType.TRIAGE,
                justification, result.confidence(), needsReview ? ReviewStatus.PENDING : ReviewStatus.NOT_REQUIRED,
                payload));
        statusChanger.change(ticket, TicketStatus.IN_TRIAGE, decisionId, "Clasificacion del agente");
        slaPlanner.plan(ticket);

        if (needsReview) {
            return TriageOutcome.LOW_CONFIDENCE;
        }
        return assignment.assignAfterTriage(ticket) ? TriageOutcome.ASSIGNED : TriageOutcome.UNASSIGNED;
    }

    private void sendToReviewWithoutClassification(AgentTicket ticket, CustomerFactor factor, String reason) {
        ticket.flagForReview();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("source", "FALLBACK");
        payload.put("failure", reason);
        payload.put("customerType", factor.customerTypeName());
        payload.put("factor", factor.value());
        payload.put("requiresReview", true);

        // Ningun ticket queda sin SLA: el que espera a un humano tambien debe vigilarse
        Optional<String> provisionalSla = slaPlanner.planProvisional(ticket);
        payload.put("provisionalSlaPriority", provisionalSla.orElse(null));

        String justification = "No se pudo clasificar automaticamente: " + reason
                + ". Se trata como confianza 0 y pasa a revision humana. " + factor.describe() + "."
                + provisionalSla.map(p -> " SLA provisional de " + p + " hasta que un humano fije la prioridad.")
                .orElse(" Sin SLA provisional: la prioridad configurada no existe en el catalogo.");
        Long decisionId = decisionLog.record(new AgentDecisionRecord(ticket.id(), DecisionType.TRIAGE,
                justification, BigDecimal.ZERO, ReviewStatus.PENDING, payload));
        statusChanger.change(ticket, TicketStatus.IN_TRIAGE, decisionId, "Triage fallido: requiere revision");
    }

    private static String justificationOf(TriageResult result) {
        return result.justification() == null || result.justification().isBlank()
                ? NO_LLM_JUSTIFICATION
                : result.justification().strip();
    }

    private record LlmOutcome(TriageResult result, String failure, boolean unavailable) {

        static LlmOutcome answered(TriageResult result) {
            return new LlmOutcome(result, null, false);
        }

        static LlmOutcome unavailable(String reason) {
            return new LlmOutcome(null, reason == null ? "sin detalle" : reason, true);
        }

        static LlmOutcome invalid(String reason) {
            return new LlmOutcome(null, reason == null ? "sin detalle" : reason, false);
        }
    }
}
