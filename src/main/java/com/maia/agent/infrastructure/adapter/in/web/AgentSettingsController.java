package com.maia.agent.infrastructure.adapter.in.web;

import com.maia.agent.application.port.in.ManageAgentSettingsUseCase;
import com.maia.agent.application.port.in.ManageAgentSettingsUseCase.UnknownAgentSettingException;
import com.maia.agent.application.port.out.AgentSettingsPort.AgentSettingEntry;
import com.maia.agent.domain.setting.InvalidAgentSettingException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Administracion en caliente de la configuracion del agente. Solo ADMIN. */
@RestController
@RequestMapping("/api/agent/settings")
@PreAuthorize("hasRole('ADMIN')")
class AgentSettingsController {

    private final ManageAgentSettingsUseCase settings;

    AgentSettingsController(ManageAgentSettingsUseCase settings) {
        this.settings = settings;
    }

    @GetMapping
    List<AgentSettingResponse> list() {
        return settings.list().stream().map(AgentSettingResponse::from).toList();
    }

    @PutMapping("/{key}")
    AgentSettingResponse update(@PathVariable String key, @Valid @RequestBody UpdateAgentSettingRequest request) {
        return AgentSettingResponse.from(settings.update(key, request.value()));
    }

    @ExceptionHandler(UnknownAgentSettingException.class)
    ProblemDetail onUnknownKey(UnknownAgentSettingException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(InvalidAgentSettingException.class)
    ProblemDetail onInvalidValue(InvalidAgentSettingException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    record UpdateAgentSettingRequest(@NotBlank @Size(max = 250) String value) {
    }

    record AgentSettingResponse(String key, String value, String description, Instant updatedAt) {

        static AgentSettingResponse from(AgentSettingEntry entry) {
            return new AgentSettingResponse(entry.key(), entry.value(), entry.description(), entry.updatedAt());
        }
    }
}
