package com.maia.administration.application.port.in;

import com.maia.administration.domain.model.Customer;
import java.util.List;

public interface ManageCustomersUseCase {

    List<Customer> findAll();

    Customer findById(Long id);

    Customer create(String name, String taxId, Long customerTypeId);

    Customer update(Long id, String name, String taxId, Long customerTypeId);

    void deactivate(Long id);
}
