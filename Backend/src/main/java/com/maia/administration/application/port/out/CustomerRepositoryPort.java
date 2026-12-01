package com.maia.administration.application.port.out;

import com.maia.administration.domain.model.Customer;
import java.util.List;
import java.util.Optional;

public interface CustomerRepositoryPort {

    List<Customer> findAllActive();

    Optional<Customer> findActiveById(Long id);

    /** Incluye los inactivos: tax_id es unico en toda la tabla. */
    boolean existsByTaxId(String taxId);

    boolean existsByTaxIdExceptId(String taxId, Long id);

    Long insert(String name, String taxId, Long customerTypeId);

    boolean update(Long id, String name, String taxId, Long customerTypeId);

    /** Tickets activos y no finales de los solicitantes del cliente. */
    boolean hasOpenTickets(Long id);

    boolean deactivate(Long id);
}
