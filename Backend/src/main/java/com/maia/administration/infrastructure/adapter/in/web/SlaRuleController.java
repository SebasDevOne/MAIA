package com.maia.administration.infrastructure.adapter.in.web;

import com.maia.administration.application.exception.ConflictException;
import com.maia.administration.application.port.in.ManageSlaRulesUseCase;
import com.maia.administration.domain.model.SlaRule;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HU-06: reglas de SLA (una por prioridad). Solo ADMIN (SecurityConfig). */
@RestController
@RequestMapping("/api/administration/sla-rules")
class SlaRuleController {

    private final ManageSlaRulesUseCase rules;

    SlaRuleController(ManageSlaRulesUseCase rules) {
        this.rules = rules;
    }

    @GetMapping
    List<SlaRule> findAll() {
        return rules.findAll();
    }

    @GetMapping("/{id}")
    SlaRule findById(@PathVariable Long id) {
        return rules.findById(id);
    }

    @PostMapping
    ResponseEntity<SlaRule> create(@Valid @RequestBody CreateSlaRuleRequest request) {
        SlaRule rule = rules.create(request.priorityId(), request.responseMinutes(), request.resolutionMinutes(),
                request.alertThresholdPct(), request.escalationThresholdPct(), request.maxAutoReassignments());
        return ResponseEntity.status(HttpStatus.CREATED).body(rule);
    }

    @PutMapping("/{id}")
    SlaRule update(@PathVariable Long id, @Valid @RequestBody UpdateSlaRuleRequest request) {
        return rules.update(id, request.responseMinutes(), request.resolutionMinutes(),
                request.alertThresholdPct(), request.escalationThresholdPct(), request.maxAutoReassignments());
    }

    /**
     * Las reglas no se eliminan: cada prioridad necesita la suya o sus tickets quedarian sin SLA (por eso
     * sla_policy no tiene borrado logico). Se editan con PUT.
     */
    @DeleteMapping("/{id}")
    void delete(@PathVariable Long id) {
        rules.findById(id);
        throw new ConflictException(
                "Una regla de SLA no se elimina porque cada prioridad necesita la suya; edítala con PUT.");
    }

    record CreateSlaRuleRequest(
            @NotNull(message = "La prioridad es obligatoria") Long priorityId,
            @Min(value = 1, message = "El tiempo de respuesta debe ser de al menos 1 minuto") int responseMinutes,
            @Min(value = 1, message = "El tiempo de resolución debe ser de al menos 1 minuto") int resolutionMinutes,
            @Min(value = 1, message = "El umbral de alerta va de 1 a 100")
            @Max(value = 100, message = "El umbral de alerta va de 1 a 100") int alertThresholdPct,
            @Min(value = 1, message = "El umbral de escalamiento va de 1 a 100")
            @Max(value = 100, message = "El umbral de escalamiento va de 1 a 100") int escalationThresholdPct,
            @Min(value = 0, message = "El máximo de reasignaciones no puede ser negativo") int maxAutoReassignments
    ) {
    }

    record UpdateSlaRuleRequest(
            @Min(value = 1, message = "El tiempo de respuesta debe ser de al menos 1 minuto") int responseMinutes,
            @Min(value = 1, message = "El tiempo de resolución debe ser de al menos 1 minuto") int resolutionMinutes,
            @Min(value = 1, message = "El umbral de alerta va de 1 a 100")
            @Max(value = 100, message = "El umbral de alerta va de 1 a 100") int alertThresholdPct,
            @Min(value = 1, message = "El umbral de escalamiento va de 1 a 100")
            @Max(value = 100, message = "El umbral de escalamiento va de 1 a 100") int escalationThresholdPct,
            @Min(value = 0, message = "El máximo de reasignaciones no puede ser negativo") int maxAutoReassignments
    ) {
    }
}
