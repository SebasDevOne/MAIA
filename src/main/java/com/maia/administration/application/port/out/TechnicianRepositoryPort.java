package com.maia.administration.application.port.out;

import com.maia.administration.domain.model.Technician;
import java.util.List;
import java.util.Optional;

public interface TechnicianRepositoryPort {

    List<Technician> findAllActive();

    Optional<Technician> findActiveById(Long userId);

    /** Incluye usuarios inactivos: el correo es unico en toda la tabla user_account. */
    boolean emailExists(String email);

    boolean emailExistsExceptUser(String email, Long userId);

    /** Crea la user_account (rol TECHNICIAN) y su fila en technician en una sola transaccion. */
    Technician insert(Technician technician, String passwordHash);

    boolean update(Technician technician);

    /** Asignaciones vigentes (sin cerrar) del tecnico. */
    boolean hasCurrentAssignments(Long userId);

    /** Borrado logico: el estado activo vive en user_account. */
    boolean deactivate(Long userId);
}
