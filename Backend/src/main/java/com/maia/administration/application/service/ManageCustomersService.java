package com.maia.administration.application.service;

import com.maia.administration.application.exception.ConflictException;
import com.maia.administration.application.exception.ResourceNotFoundException;
import com.maia.administration.application.port.in.ManageCustomersUseCase;
import com.maia.administration.application.port.out.CustomerRepositoryPort;
import com.maia.administration.application.port.out.CustomerTypeRepositoryPort;
import com.maia.administration.domain.model.Customer;
import java.util.List;

/**
 * HU-23: clientes y su tipo. El tipo es opcional (sin tipo el agente aplica el factor neutro 1.00); si se envia,
 * debe estar activo. El factor que ve el agente es el del tipo asignado.
 */
public class ManageCustomersService implements ManageCustomersUseCase {

    private final CustomerRepositoryPort customers;
    private final CustomerTypeRepositoryPort types;

    public ManageCustomersService(CustomerRepositoryPort customers, CustomerTypeRepositoryPort types) {
        this.customers = customers;
        this.types = types;
    }

    @Override
    public List<Customer> findAll() {
        return customers.findAllActive();
    }

    @Override
    public Customer findById(Long id) {
        return customers.findActiveById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró un cliente activo con ID: " + id));
    }

    @Override
    public Customer create(String name, String taxId, Long customerTypeId) {
        Customer valid = new Customer(null, name, taxId, customerTypeId, null, null, true);
        requireActiveType(customerTypeId);
        if (valid.taxId() != null && customers.existsByTaxId(valid.taxId())) {
            throw new ConflictException("Ya existe un cliente con la identificación: " + valid.taxId());
        }
        Long id = customers.insert(valid.name(), valid.taxId(), customerTypeId);
        return findById(id);
    }

    @Override
    public Customer update(Long id, String name, String taxId, Long customerTypeId) {
        findById(id);
        Customer valid = new Customer(id, name, taxId, customerTypeId, null, null, true);
        requireActiveType(customerTypeId);
        if (valid.taxId() != null && customers.existsByTaxIdExceptId(valid.taxId(), id)) {
            throw new ConflictException("Ya existe un cliente con la identificación: " + valid.taxId());
        }
        if (!customers.update(id, valid.name(), valid.taxId(), customerTypeId)) {
            throw new ResourceNotFoundException("No se encontró un cliente activo con ID: " + id);
        }
        return findById(id);
    }

    @Override
    public void deactivate(Long id) {
        findById(id);
        if (customers.hasOpenTickets(id)) {
            throw new ConflictException(
                    "No se puede desactivar el cliente porque sus solicitantes tienen tickets abiertos.");
        }
        if (!customers.deactivate(id)) {
            throw new ResourceNotFoundException("No se encontró un cliente activo con ID: " + id);
        }
    }

    private void requireActiveType(Long customerTypeId) {
        if (customerTypeId != null && types.findActiveById(customerTypeId).isEmpty()) {
            throw new ResourceNotFoundException(
                    "No se encontró un tipo de cliente activo con ID: " + customerTypeId);
        }
    }
}
