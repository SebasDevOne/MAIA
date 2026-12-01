package com.maia.agent.infrastructure.adapter.out.persistence;

import org.springframework.data.domain.Limit;
import com.maia.agent.application.port.out.AtRiskTicketPort;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class JpaAtRiskTicketAdapter implements AtRiskTicketPort {

    private final TicketSlaJpaRepository slaRepository;

    JpaAtRiskTicketAdapter(TicketSlaJpaRepository slaRepository) {
        this.slaRepository = slaRepository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
    public List<Long> findCandidateIds(int limit) {
        return slaRepository.findAtRiskCandidateIds(Limit.of(limit));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<RiskSnapshot> findRisk(Long ticketId) {
        return slaRepository.findById(ticketId)
                .map(sla -> new RiskSnapshot(sla.getTicketId(), sla.getResolutionDueAt(), sla.isAtRisk()));
    }
}
