package com.maia.agent.application.service;

import com.maia.agent.application.port.in.ReadAgentSettingsUseCase;
import com.maia.agent.application.port.in.ScanAtRiskTicketsUseCase;
import com.maia.agent.application.port.out.AssignmentPort;
import com.maia.agent.application.port.out.AssignmentPort.CurrentAssignment;
import com.maia.agent.application.port.out.AtRiskTicketPort;
import com.maia.agent.application.port.out.AtRiskTicketPort.RiskSnapshot;
import com.maia.agent.application.port.out.DecisionLogPort;
import com.maia.agent.application.port.out.DecisionLogPort.AgentDecisionRecord;
import com.maia.agent.application.port.out.SlaPolicyPort;
import com.maia.agent.application.port.out.TicketPort;
import com.maia.agent.application.port.out.TicketSlaPort;
import com.maia.agent.application.port.out.UnitOfWorkPort;
import com.maia.agent.application.service.TechnicianAllocator.Allocation;
import com.maia.agent.domain.model.AgentTicket;
import com.maia.agent.domain.model.AssignmentEndReason;
import com.maia.agent.domain.model.DecisionType;
import com.maia.agent.domain.model.EscalationPolicy;
import com.maia.agent.domain.model.EscalationPolicy.EscalationAction;
import com.maia.agent.domain.model.EscalationPolicy.EscalationContext;
import com.maia.agent.domain.model.ReviewStatus;
import com.maia.agent.domain.model.SlaPolicy;
import com.maia.agent.domain.model.TicketStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * HU-15 (escalamiento y reasignacion) con el limite de HU-16. Cada ticket se procesa en su propia transaccion;
 * ante conflicto de version se reintenta una vez y luego se omite hasta el siguiente ciclo.
 */
public class EscalationService implements ScanAtRiskTicketsUseCase {

    private static final Logger log = LoggerFactory.getLogger(EscalationService.class);
    private static final BigDecimal RULE_CONFIDENCE = BigDecimal.ONE;

    private final AtRiskTicketPort atRiskTickets;
    private final TicketPort tickets;
    private final SlaPolicyPort slaPolicies;
    private final TicketSlaPort ticketSla;
    private final AssignmentPort assignments;
    private final TechnicianAllocator allocator;
    private final DecisionLogPort decisionLog;
    private final AgentStatusChanger statusChanger;
    private final HandoffService handoff;
    private final ReadAgentSettingsUseCase settings;
    private final UnitOfWorkPort unitOfWork;
    private final Clock clock;
    private final int batchSize;

    public EscalationService(AtRiskTicketPort atRiskTickets, TicketPort tickets, SlaPolicyPort slaPolicies,
                             TicketSlaPort ticketSla, AssignmentPort assignments, TechnicianAllocator allocator,
                             DecisionLogPort decisionLog, AgentStatusChanger statusChanger, HandoffService handoff,
                             ReadAgentSettingsUseCase settings, UnitOfWorkPort unitOfWork, Clock clock, int batchSize) {
        this.atRiskTickets = atRiskTickets;
        this.tickets = tickets;
        this.slaPolicies = slaPolicies;
        this.ticketSla = ticketSla;
        this.assignments = assignments;
        this.allocator = allocator;
        this.decisionLog = decisionLog;
        this.statusChanger = statusChanger;
        this.handoff = handoff;
        this.settings = settings;
        this.unitOfWork = unitOfWork;
        this.clock = clock;
        this.batchSize = batchSize;
    }

    @Override
    public ScanReport scan() {
        List<Long> candidates = unitOfWork.inTransaction(() -> atRiskTickets.findCandidateIds(batchSize));
        int reassigned = 0;
        int escalated = 0;
        int handedOff = 0;
        int skipped = 0;
        int failed = 0;
        for (Long ticketId : candidates) {
            try {
                AtomicReference<Outcome> outcome = new AtomicReference<>(Outcome.SKIPPED);
                boolean done = ConflictRetry.runWithSingleRetry("Escalamiento", ticketId,
                        () -> unitOfWork.inTransaction(() -> {
                            outcome.set(process(ticketId));
                            return true;
                        }));
                switch (done ? outcome.get() : Outcome.SKIPPED) {
                    case REASSIGNED -> reassigned++;
                    case ESCALATED -> escalated++;
                    case HANDED_OFF -> handedOff++;
                    case SKIPPED -> skipped++;
                }
            } catch (RuntimeException ex) {
                // Una transaccion por ticket: si falla uno, se registra y se sigue con los demas
                failed++;
                log.error("Fallo el escalamiento del ticket {}; se reintenta en el siguiente ciclo", ticketId, ex);
            }
        }
        ScanReport report = new ScanReport(candidates.size(), reassigned, escalated, handedOff, skipped, failed);
        if (!candidates.isEmpty()) {
            log.info("Barrido de riesgo: {}", report);
        }
        return report;
    }

    private Outcome process(Long ticketId) {
        Optional<AgentTicket> found = tickets.findById(ticketId);
        Optional<RiskSnapshot> risk = atRiskTickets.findRisk(ticketId);
        // Revalidacion dentro de la transaccion: el ticket pudo cambiar desde el listado
        if (found.isEmpty() || risk.isEmpty() || !risk.get().atRisk()
                || !found.get().active() || found.get().requiresReview()) {
            return Outcome.SKIPPED;
        }
        AgentTicket ticket = found.get();
        Instant now = clock.instant();
        Optional<CurrentAssignment> current = assignments.findCurrent(ticketId);

        Map<String, Object> context = new LinkedHashMap<>();
        context.put("previousTechnicianId", current.map(CurrentAssignment::technicianId).orElse(null));

        if (ticket.priorityId() == null || ticket.categoryId() == null) {
            handoff.handOff(ticket, "el ticket no tiene categoria o prioridad para reasignarlo", context, now);
            tickets.save(ticket);
            return Outcome.HANDED_OFF;
        }
        SlaPolicy policy = slaPolicies.findByPriorityId(ticket.priorityId())
                .orElseThrow(() -> new IllegalStateException("La prioridad " + ticket.priorityId()
                        + " no tiene sla_policy"));

        EscalationContext decisionContext = new EscalationContext(now, ticket.createdAt(),
                risk.get().resolutionDueAt(), policy.escalationThresholdPct(), ticket.requiredSupportLevel(),
                ticket.autoReassignmentCount(), policy.maxAutoReassignments(),
                current.map(CurrentAssignment::assignedAt).orElse(null), settings.escalationCooldown());
        EscalationAction action = EscalationPolicy.decide(decisionContext);
        context.put("consumedPct", decisionContext.consumedPct());
        context.put("escalationThresholdPct", policy.escalationThresholdPct());
        context.put("maxAutoReassignments", policy.maxAutoReassignments());

        return switch (action) {
            case SKIP_COOLDOWN -> Outcome.SKIPPED;
            case HANDOFF_LIMIT_REACHED -> {
                handoff.handOff(ticket, "se alcanzo el limite de reasignaciones automaticas ("
                        + ticket.autoReassignmentCount() + "/" + policy.maxAutoReassignments() + ")", context, now);
                tickets.save(ticket);
                yield Outcome.HANDED_OFF;
            }
            case ESCALATE -> escalate(ticket, current, context, now);
            case REASSIGN -> reassign(ticket, current, context, now);
        };
    }

    private Outcome escalate(AgentTicket ticket, Optional<CurrentAssignment> current, Map<String, Object> context,
                             Instant now) {
        int targetLevel = ticket.requiredSupportLevel() + 1;
        Optional<Allocation> allocation = allocator.allocate(ticket.categoryId(), targetLevel, excluded(current));
        if (allocation.isEmpty()) {
            return handOffNoTechnician(ticket, context, now,
                    "no hay tecnico elegible de nivel >= " + targetLevel + " para escalar");
        }
        if (!statusChanger.canChange(ticket, TicketStatus.ESCALATED)) {
            return handOffInvalidTransition(ticket, TicketStatus.ESCALATED, context, now);
        }
        ticket.escalateSupportLevel();
        String justification = "Escalamiento: se consumio el " + context.get("consumedPct")
                + "% del tiempo de resolucion (umbral " + context.get("escalationThresholdPct")
                + "%). El nivel requerido sube a " + targetLevel + " y se reasigna al tecnico "
                + allocation.get().technician().technicianId() + " (menor carga entre los de ese nivel).";
        moveToTechnician(ticket, current, allocation.get(), DecisionType.ESCALATION, TicketStatus.ESCALATED,
                AssignmentEndReason.ESCALATED, justification, context, now);
        return Outcome.ESCALATED;
    }

    private Outcome reassign(AgentTicket ticket, Optional<CurrentAssignment> current, Map<String, Object> context,
                             Instant now) {
        Optional<Allocation> allocation =
                allocator.allocate(ticket.categoryId(), ticket.requiredSupportLevel(), excluded(current));
        if (allocation.isEmpty()) {
            return handOffNoTechnician(ticket, context, now, "no hay otro tecnico elegible para reasignar");
        }
        if (!statusChanger.canChange(ticket, TicketStatus.ASSIGNED)) {
            return handOffInvalidTransition(ticket, TicketStatus.ASSIGNED, context, now);
        }
        String justification = "Reasignacion: ticket en riesgo con " + context.get("consumedPct")
                + "% del tiempo de resolucion consumido (umbral de escalamiento "
                + context.get("escalationThresholdPct") + "%, nivel " + ticket.requiredSupportLevel()
                + "). Pasa al tecnico " + allocation.get().technician().technicianId()
                + ", distinto del actual y con menor carga.";
        moveToTechnician(ticket, current, allocation.get(), DecisionType.REASSIGNMENT, TicketStatus.ASSIGNED,
                AssignmentEndReason.REASSIGNED, justification, context, now);
        return Outcome.REASSIGNED;
    }

    private void moveToTechnician(AgentTicket ticket, Optional<CurrentAssignment> current, Allocation allocation,
                                  DecisionType type, TicketStatus targetStatus, AssignmentEndReason endReason,
                                  String justification, Map<String, Object> context, Instant now) {
        Map<String, Object> payload = new LinkedHashMap<>(context);
        payload.putAll(AutoAssignmentService.assignmentPayload(ticket, allocation));
        payload.put("autoReassignmentCount", ticket.autoReassignmentCount() + 1);

        Long decisionId = decisionLog.record(new AgentDecisionRecord(ticket.id(), type, justification,
                RULE_CONFIDENCE, ReviewStatus.NOT_REQUIRED, payload));
        current.ifPresent(assignment -> assignments.close(assignment.id(), now, endReason));
        assignments.create(ticket.id(), allocation.technician().technicianId(), decisionId, now);
        ticket.registerAutoReassignment();
        statusChanger.change(ticket, targetStatus, decisionId,
                type == DecisionType.ESCALATION ? "Escalamiento automatico por SLA" : "Reasignacion automatica por SLA");
        ticketSla.markEvaluated(ticket.id(), now, true);
        tickets.save(ticket);
    }

    private Outcome handOffNoTechnician(AgentTicket ticket, Map<String, Object> context, Instant now, String reason) {
        handoff.handOff(ticket, reason, context, now);
        tickets.save(ticket);
        return Outcome.HANDED_OFF;
    }

    /**
     * El catalogo no permite al agente ese cambio de estado: es un error de programacion o de configuracion.
     * Se registra como error y se entrega a un humano para no reintentarlo en bucle.
     */
    private Outcome handOffInvalidTransition(AgentTicket ticket, TicketStatus target, Map<String, Object> context,
                                             Instant now) {
        log.error("Transicion {} -> {} no permitida para AGENT en el ticket {}; revisar ticket_status_transition",
                ticket.status(), target, ticket.id());
        return handOffNoTechnician(ticket, context, now,
                "la transicion " + ticket.status() + " -> " + target + " no esta permitida para el agente");
    }

    private static Set<Long> excluded(Optional<CurrentAssignment> current) {
        return current.map(a -> Set.of(a.technicianId())).orElse(Set.of());
    }

    private enum Outcome {
        REASSIGNED, ESCALATED, HANDED_OFF, SKIPPED
    }
}
