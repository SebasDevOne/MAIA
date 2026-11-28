package com.maia.administration.application.port.out;

import com.maia.administration.domain.model.CustomerType;
import java.util.List;
import java.util.Optional;

public interface CustomerTypeRepositoryPort {

    List<CustomerType> findAllActive();

    Optional<CustomerType> findActiveById(Long id);

    /** Incluye los inactivos: el nombre es unico en toda la tabla. */
    boolean existsByName(String name);

    boolean existsByNameExceptId(String name, Long id);

    CustomerType insert(CustomerType type);

    boolean update(CustomerType type);

    boolean hasActiveCustomers(Long id);

    boolean deactivate(Long id);
}
