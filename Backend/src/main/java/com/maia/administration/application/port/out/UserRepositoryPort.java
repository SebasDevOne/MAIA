package com.maia.administration.application.port.out;

import com.maia.administration.domain.model.UserSummary;
import com.maia.shared.security.Role;
import com.maia.shared.web.PageParams;
import com.maia.shared.web.Paged;
import java.util.Optional;

public interface UserRepositoryPort {

    Paged<UserSummary> search(Role role, Boolean active, String text, PageParams page);

    Optional<UserSummary> findById(long id);

    /** Incluye usuarios inactivos. */
    boolean emailExists(String email);

    long insert(String fullName, String email, String passwordHash, Role role);

    void changeRole(long userId, Role role);

    void setActive(long userId, boolean active);

    /** Crea o mueve la fila de solicitante del usuario. */
    void linkToCustomer(long userId, long customerId);

    boolean hasRequester(long userId);

    /** Crea la ficha de tecnico si falta; si existe, actualiza nivel y capacidad y lo deja disponible. */
    void saveTechnicianProfile(long userId, int supportLevel, int maxCapacity);

    void markUnavailable(long userId);

    boolean hasCurrentAssignments(long userId);
}
