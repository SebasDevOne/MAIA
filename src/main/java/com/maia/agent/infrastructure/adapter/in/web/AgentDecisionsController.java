package com.maia.agent.infrastructure.adapter.in.web;

import com.maia.agent.application.port.in.ReadAgentDecisionsUseCase;
import com.maia.agent.application.port.in.ReadAgentDecisionsUseCase.AgentDecisionView;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** HU-17: consulta del registro de decisiones del agente por ticket. Solo ADMIN. */
@RestController
@RequestMapping("/api/agent/decisions")
@PreAuthorize("hasRole('ADMIN')")
class AgentDecisionsController {

    private final ReadAgentDecisionsUseCase decisions;

    AgentDecisionsController(ReadAgentDecisionsUseCase decisions) {
        this.decisions = decisions;
    }

    @GetMapping
    List<AgentDecisionView> byTicket(@RequestParam Long ticketId) {
        return decisions.findByTicket(ticketId);
    }
}
