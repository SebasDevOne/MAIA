package com.maia.administration.infrastructure.adapter.in.web;

import com.maia.administration.application.port.in.ManageTechnicianSkillsUseCase;
import com.maia.administration.domain.model.TechnicianSkill;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HU-06: especialidades de un tecnico (una por categoria). Solo ADMIN (SecurityConfig). */
@RestController
@RequestMapping("/api/administration/technicians/{technicianId}/skills")
class TechnicianSkillController {

    private final ManageTechnicianSkillsUseCase skills;

    TechnicianSkillController(ManageTechnicianSkillsUseCase skills) {
        this.skills = skills;
    }

    @GetMapping
    List<TechnicianSkill> findAll(@PathVariable Long technicianId) {
        return skills.findByTechnician(technicianId);
    }

    /** Crea la especialidad o actualiza su nivel (PUT idempotente por categoria). */
    @PutMapping("/{categoryId}")
    TechnicianSkill assign(@PathVariable Long technicianId, @PathVariable Long categoryId,
                           @Valid @RequestBody SkillRequest request) {
        return skills.assign(technicianId, categoryId, request.skillLevel());
    }

    @DeleteMapping("/{categoryId}")
    ResponseEntity<Void> remove(@PathVariable Long technicianId, @PathVariable Long categoryId) {
        skills.remove(technicianId, categoryId);
        return ResponseEntity.noContent().build();
    }

    record SkillRequest(
            @Min(value = 1, message = "El nivel va de 1 a 5")
            @Max(value = 5, message = "El nivel va de 1 a 5") int skillLevel
    ) {
    }
}
