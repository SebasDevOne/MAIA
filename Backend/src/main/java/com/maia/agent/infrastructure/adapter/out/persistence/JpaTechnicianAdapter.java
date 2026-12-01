package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.domain.model.TechnicianWorkload;
import com.maia.agent.application.port.out.TechnicianPort;
import com.maia.agent.domain.model.TechnicianCandidate;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class JpaTechnicianAdapter implements TechnicianPort {

    private final TechnicianJpaRepository repository;

    JpaTechnicianAdapter(TechnicianJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<TechnicianCandidate> findEligible(Long categoryId, int minSupportLevel) {
        return repository.findEligible(categoryId, (short) minSupportLevel).stream()
                .map(JpaTechnicianAdapter::toCandidate)
                .toList();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<TechnicianCandidate> lockAndReload(long technicianId, Long categoryId, int minSupportLevel) {
        if (repository.lockById(technicianId).isEmpty()) {
            return Optional.empty();
        }
        // Con la fila bloqueada, la carga leida ya incluye cualquier asignacion confirmada por otra transaccion
        return repository.findEligibleById(technicianId, categoryId, (short) minSupportLevel)
                .map(JpaTechnicianAdapter::toCandidate);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<TechnicianWorkload> lockWorkload(long technicianId) {
        if (repository.lockById(technicianId).isEmpty()) {
            return Optional.empty();
        }
        return repository.findWorkload(technicianId)
                .map(row -> new TechnicianWorkload(row.active(), row.available(), row.currentLoad().intValue(),
                        row.maxCapacity()));
    }

    private static TechnicianCandidate toCandidate(TechnicianLoadRow row) {
        return new TechnicianCandidate(row.technicianId(), row.supportLevel(), row.skillLevel(),
                row.currentLoad().intValue(), row.maxCapacity());
    }
}
