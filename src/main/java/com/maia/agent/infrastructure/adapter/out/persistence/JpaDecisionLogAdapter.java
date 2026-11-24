package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.DecisionLogPort;
import java.math.RoundingMode;
import java.time.Clock;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bitacora de decisiones en agent_decision. Se une a la transaccion del caso de uso (MANDATORY):
 * la decision y los cambios que justifica se confirman o se revierten juntos.
 */
@Component
class JpaDecisionLogAdapter implements DecisionLogPort {

    private final AgentDecisionJpaRepository repository;
    private final Clock clock;

    JpaDecisionLogAdapter(AgentDecisionJpaRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Long record(AgentDecisionRecord decision) {
        AgentDecisionEntity entity = new AgentDecisionEntity(
                decision.ticketId(),
                decision.type(),
                decision.justification(),
                decision.confidence().setScale(3, RoundingMode.HALF_UP),
                decision.reviewStatus(),
                decision.payload(),
                clock.instant());
        // saveAndFlush: el id se necesita de inmediato para el historial y la asignacion
        return repository.saveAndFlush(entity).getId();
    }
}
