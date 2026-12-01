package com.maia.administration.application.service;

import com.maia.administration.application.exception.ConflictException;
import com.maia.administration.application.exception.ResourceNotFoundException;
import com.maia.administration.application.port.in.ManageSlaRulesUseCase;
import com.maia.administration.application.port.out.SlaRuleRepositoryPort;
import com.maia.administration.domain.model.SlaRule;
import java.util.List;

/**
 * HU-06: reglas de SLA. Cada prioridad tiene exactamente una regla y no se elimina: sin ella, los tickets de esa
 * prioridad quedarian sin SLA posible (por eso la tabla no tiene borrado logico). Un cambio aplica a los tickets
 * que se clasifiquen o reprioricen desde ese momento; los vencimientos ya calculados no se tocan.
 */
public class ManageSlaRulesService implements ManageSlaRulesUseCase {

    private final SlaRuleRepositoryPort rules;

    public ManageSlaRulesService(SlaRuleRepositoryPort rules) {
        this.rules = rules;
    }

    @Override
    public List<SlaRule> findAll() {
        return rules.findAll();
    }

    @Override
    public SlaRule findById(Long id) {
        return rules.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la regla de SLA con ID: " + id));
    }

    @Override
    public SlaRule create(Long priorityId, int responseMinutes, int resolutionMinutes, int alertThresholdPct,
                          int escalationThresholdPct, int maxAutoReassignments) {
        SlaRule rule = new SlaRule(null, priorityId, null, responseMinutes, resolutionMinutes, alertThresholdPct,
                escalationThresholdPct, maxAutoReassignments);
        if (!rules.priorityExists(priorityId)) {
            throw new ResourceNotFoundException("No existe la prioridad con ID: " + priorityId);
        }
        if (rules.existsByPriorityId(priorityId)) {
            throw new ConflictException("La prioridad " + priorityId + " ya tiene una regla de SLA; edítala.");
        }
        return rules.insert(rule);
    }

    @Override
    public SlaRule update(Long id, int responseMinutes, int resolutionMinutes, int alertThresholdPct,
                          int escalationThresholdPct, int maxAutoReassignments) {
        SlaRule current = findById(id);
        SlaRule updated = new SlaRule(id, current.priorityId(), current.priorityName(), responseMinutes,
                resolutionMinutes, alertThresholdPct, escalationThresholdPct, maxAutoReassignments);
        if (!rules.update(updated)) {
            throw new ResourceNotFoundException("No se encontró la regla de SLA con ID: " + id);
        }
        return updated;
    }
}
