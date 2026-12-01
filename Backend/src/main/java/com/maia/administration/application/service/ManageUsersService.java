package com.maia.administration.application.service;

import com.maia.administration.application.exception.ConflictException;
import com.maia.administration.application.exception.ResourceNotFoundException;
import com.maia.administration.application.port.out.CustomerRepositoryPort;
import com.maia.administration.application.port.out.UserRepositoryPort;
import com.maia.administration.domain.model.UserSummary;
import com.maia.shared.error.BadRequestException;
import com.maia.shared.security.Role;
import com.maia.shared.security.session.SessionStore;
import com.maia.shared.web.PageParams;
import com.maia.shared.web.Paged;
import java.util.Locale;
import java.util.function.UnaryOperator;
import org.springframework.transaction.annotation.Transactional;

/**
 * HU-03: cuentas y roles. Cambiar el rol o desactivar una cuenta cierra sus sesiones, asi que el cambio rige desde el
 * siguiente inicio de sesion. Nadie puede cambiar su propio rol ni desactivarse, para no quedarse sin administrador.
 */
public class ManageUsersService {

    private final UserRepositoryPort users;
    private final CustomerRepositoryPort customers;
    private final SessionStore sessions;
    private final UnaryOperator<String> passwordHasher;

    public ManageUsersService(UserRepositoryPort users, CustomerRepositoryPort customers, SessionStore sessions,
                              UnaryOperator<String> passwordHasher) {
        this.users = users;
        this.customers = customers;
        this.sessions = sessions;
        this.passwordHasher = passwordHasher;
    }

    public Paged<UserSummary> search(Role role, Boolean active, String text, PageParams page) {
        return users.search(role, active, text, page);
    }

    public UserSummary findById(long id) {
        return users.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontro un usuario con ID: " + id));
    }

    /** Los tecnicos se crean en su propio recurso porque necesitan nivel y capacidad. */
    @Transactional
    public UserSummary create(String fullName, String email, String password, Role role, Long customerId) {
        if (role == Role.TECHNICIAN) {
            throw new BadRequestException("Los tecnicos se crean en /api/administration/technicians", "role");
        }
        String normalized = email.strip().toLowerCase(Locale.ROOT);
        if (users.emailExists(normalized)) {
            throw new com.maia.shared.error.ConflictException("Ya existe un usuario con el correo: " + normalized,
                    "email");
        }
        if (role == Role.CUSTOMER) {
            requireCustomer(customerId);
        }
        long id = users.insert(fullName.strip(), normalized, passwordHasher.apply(password), role);
        if (role == Role.CUSTOMER) {
            users.linkToCustomer(id, customerId);
        }
        return findById(id);
    }

    @Transactional
    public UserSummary changeRole(long actorId, long userId, Role role, Long customerId, Integer supportLevel,
                                  Integer maxCapacity) {
        requireOtherUser(actorId, userId);
        UserSummary user = findById(userId);
        if (user.role() == Role.TECHNICIAN && role != Role.TECHNICIAN) {
            requireNoAssignments(userId);
            users.markUnavailable(userId);
        }
        if (role == Role.CUSTOMER) {
            if (customerId != null || !users.hasRequester(userId)) {
                requireCustomer(customerId);
                users.linkToCustomer(userId, customerId);
            }
        }
        users.changeRole(userId, role);
        boolean profileChanges = user.role() != Role.TECHNICIAN || supportLevel != null || maxCapacity != null;
        if (role == Role.TECHNICIAN && profileChanges) {
            users.saveTechnicianProfile(userId, supportLevel == null ? 1 : supportLevel,
                    maxCapacity == null ? 5 : maxCapacity);
        }
        if (user.role() != role) {
            sessions.revokeAllOfUser(userId);
        }
        return findById(userId);
    }

    @Transactional
    public UserSummary moveToCustomer(long userId, long customerId) {
        if (findById(userId).role() != Role.CUSTOMER) {
            throw new ConflictException("Solo los usuarios con rol CUSTOMER pertenecen a un cliente");
        }
        requireCustomer(customerId);
        users.linkToCustomer(userId, customerId);
        return findById(userId);
    }

    @Transactional
    public UserSummary setActive(long actorId, long userId, boolean active) {
        requireOtherUser(actorId, userId);
        UserSummary user = findById(userId);
        if (!active) {
            if (user.role() == Role.TECHNICIAN) {
                requireNoAssignments(userId);
            }
            sessions.revokeAllOfUser(userId);
        }
        users.setActive(userId, active);
        return findById(userId);
    }

    private static void requireOtherUser(long actorId, long userId) {
        if (actorId == userId) {
            throw new ConflictException("No puedes cambiar tu propio rol ni desactivar tu propia cuenta");
        }
    }

    private void requireNoAssignments(long userId) {
        if (users.hasCurrentAssignments(userId)) {
            throw new ConflictException("El tecnico tiene tickets asignados; reasignalos primero");
        }
    }

    private void requireCustomer(Long customerId) {
        if (customerId == null) {
            throw new BadRequestException("Indica el cliente al que pertenece el solicitante", "customerId");
        }
        if (customers.findActiveById(customerId).isEmpty()) {
            throw new ResourceNotFoundException("No se encontro un cliente activo con ID: " + customerId);
        }
    }
}
