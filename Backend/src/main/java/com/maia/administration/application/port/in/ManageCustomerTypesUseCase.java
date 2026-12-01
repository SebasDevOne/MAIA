package com.maia.administration.application.port.in;

import com.maia.administration.domain.model.CustomerType;
import java.math.BigDecimal;
import java.util.List;

public interface ManageCustomerTypesUseCase {

    List<CustomerType> findAll();

    CustomerType findById(Long id);

    CustomerType create(String name, BigDecimal priorityFactor);

    CustomerType update(Long id, String name, BigDecimal priorityFactor);

    void deactivate(Long id);
}
