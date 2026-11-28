package com.maia.administration.application.service;

import com.maia.administration.application.exception.ConflictException;
import com.maia.administration.application.exception.ResourceNotFoundException;
import com.maia.administration.application.port.in.ManageCustomerTypesUseCase;
import com.maia.administration.application.port.out.CustomerTypeRepositoryPort;
import com.maia.administration.domain.model.CustomerType;
import java.math.BigDecimal;
import java.util.List;

/** HU-23: tipos de cliente y su factor de prioridad, con borrado logico (HU-07). */
public class ManageCustomerTypesService implements ManageCustomerTypesUseCase {

    private final CustomerTypeRepositoryPort types;

    public ManageCustomerTypesService(CustomerTypeRepositoryPort types) {
        this.types = types;
    }

    @Override
    public List<CustomerType> findAll() {
        return types.findAllActive();
    }

    @Override
    public CustomerType findById(Long id) {
        return types.findActiveById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No se encontró un tipo de cliente activo con ID: " + id));
    }

    @Override
    public CustomerType create(String name, BigDecimal priorityFactor) {
        CustomerType type = new CustomerType(null, name, priorityFactor, true);
        if (types.existsByName(type.name())) {
            throw new ConflictException("Ya existe un tipo de cliente con el nombre: " + type.name());
        }
        return types.insert(type);
    }

    @Override
    public CustomerType update(Long id, String name, BigDecimal priorityFactor) {
        findById(id);
        CustomerType updated = new CustomerType(id, name, priorityFactor, true);
        if (types.existsByNameExceptId(updated.name(), id)) {
            throw new ConflictException("Ya existe un tipo de cliente con el nombre: " + updated.name());
        }
        if (!types.update(updated)) {
            throw new ResourceNotFoundException("No se encontró un tipo de cliente activo con ID: " + id);
        }
        return updated;
    }

    @Override
    public void deactivate(Long id) {
        findById(id);
        if (types.hasActiveCustomers(id)) {
            throw new ConflictException(
                    "No se puede desactivar el tipo de cliente porque hay clientes activos que lo usan.");
        }
        if (!types.deactivate(id)) {
            throw new ResourceNotFoundException("No se encontró un tipo de cliente activo con ID: " + id);
        }
    }
}
