package com.maia.administration.application.service;

import com.maia.administration.application.exception.ConflictException;
import com.maia.administration.application.exception.ResourceNotFoundException;
import com.maia.administration.application.port.in.ManageTechniciansUseCase;
import com.maia.administration.application.port.out.TechnicianRepositoryPort;
import com.maia.administration.domain.model.Technician;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * HU-06: tecnicos. Un tecnico es una user_account con rol TECHNICIAN; el borrado logico (HU-07) lo marca inactivo en
 * user_account, asi que ya no puede iniciar sesion ni aparece en las listas, pero sus asignaciones pasadas se conservan.
 */
public class ManageTechniciansService implements ManageTechniciansUseCase {

    // Minimo 8 y maximo 72 (limite de BCrypt), con al menos una letra y un numero
    private static final Pattern PASSWORD = Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d).{8,72}$");

    private final TechnicianRepositoryPort technicians;
    private final UnaryOperator<String> passwordHasher;

    public ManageTechniciansService(TechnicianRepositoryPort technicians, UnaryOperator<String> passwordHasher) {
        this.technicians = technicians;
        this.passwordHasher = passwordHasher;
    }

    @Override
    public List<Technician> findAll() {
        return technicians.findAllActive();
    }

    @Override
    public Technician findById(Long userId) {
        return technicians.findActiveById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No se encontró un técnico activo con ID: " + userId));
    }

    @Override
    public Technician create(String fullName, String email, String phone, String password, int supportLevel,
                             int maxCapacity) {
        Technician technician = new Technician(null, fullName, email, phone, supportLevel, maxCapacity, true, true);
        if (password == null || !PASSWORD.matcher(password).matches()) {
            throw new IllegalArgumentException(
                    "La contraseña debe tener de 8 a 72 caracteres, con al menos una letra y un número");
        }
        if (technicians.emailExists(technician.email())) {
            throw new ConflictException("Ya existe un usuario con el correo: " + technician.email());
        }
        return technicians.insert(technician, passwordHasher.apply(password));
    }

    @Override
    public Technician update(Long userId, String fullName, String email, String phone, int supportLevel,
                             int maxCapacity, boolean available) {
        findById(userId);
        Technician updated = new Technician(userId, fullName, email, phone, supportLevel, maxCapacity, available,
                true);
        if (technicians.emailExistsExceptUser(updated.email(), userId)) {
            throw new ConflictException("Ya existe un usuario con el correo: " + updated.email());
        }
        if (!technicians.update(updated)) {
            throw new ResourceNotFoundException("No se encontró un técnico activo con ID: " + userId);
        }
        return updated;
    }

    @Override
    public void deactivate(Long userId) {
        findById(userId);
        if (technicians.hasCurrentAssignments(userId)) {
            throw new ConflictException(
                    "No se puede desactivar al técnico porque tiene tickets asignados; reasígnalos primero.");
        }
        if (!technicians.deactivate(userId)) {
            throw new ResourceNotFoundException("No se encontró un técnico activo con ID: " + userId);
        }
    }
}
