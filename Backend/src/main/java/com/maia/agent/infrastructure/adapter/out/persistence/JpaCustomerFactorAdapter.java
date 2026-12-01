package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.CustomerFactorPort;
import com.maia.agent.domain.model.CustomerFactor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class JpaCustomerFactorAdapter implements CustomerFactorPort {

    private final CustomerTypeJpaRepository repository;

    JpaCustomerFactorAdapter(CustomerTypeJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerFactor findForTicket(Long ticketId) {
        // Cliente sin tipo: nombre y factor nulos -> factor neutro
        return repository.findFactorByTicketId(ticketId)
                .map(row -> CustomerFactor.of(row.typeName(), row.factor()))
                .orElseGet(CustomerFactor::neutral);
    }
}
