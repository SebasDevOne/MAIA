package com.maia.administration.application.port.in;

import com.maia.administration.domain.model.Technician;
import java.util.List;

public interface ManageTechniciansUseCase {

    List<Technician> findAll();

    Technician findById(Long userId);

    Technician create(String fullName, String email, String phone, String password, int supportLevel,
                      int maxCapacity);

    Technician update(Long userId, String fullName, String email, String phone, int supportLevel,
                      int maxCapacity, boolean available);

    void deactivate(Long userId);
}
