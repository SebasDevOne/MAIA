package com.maia.administration.infrastructure.adapter.in.web;

import com.maia.administration.application.port.in.ManageTechniciansUseCase;
import com.maia.administration.domain.model.Technician;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HU-06: tecnicos. Solo ADMIN (SecurityConfig). La contrasena nunca se devuelve. */
@RestController
@RequestMapping("/api/administration/technicians")
class TechnicianController {

    private static final String PHONE_REGEX = "^$|^\\+?[0-9 ()-]{7,20}$";

    private final ManageTechniciansUseCase technicians;

    TechnicianController(ManageTechniciansUseCase technicians) {
        this.technicians = technicians;
    }

    @GetMapping
    List<Technician> findAll() {
        return technicians.findAll();
    }

    @GetMapping("/{id}")
    Technician findById(@PathVariable Long id) {
        return technicians.findById(id);
    }

    @PostMapping
    ResponseEntity<Technician> create(@Valid @RequestBody CreateTechnicianRequest request) {
        Technician technician = technicians.create(request.fullName(), request.email(), request.phone(),
                request.password(), request.supportLevel(), request.maxCapacity());
        return ResponseEntity.status(HttpStatus.CREATED).body(technician);
    }

    @PutMapping("/{id}")
    Technician update(@PathVariable Long id, @Valid @RequestBody UpdateTechnicianRequest request) {
        return technicians.update(id, request.fullName(), request.email(), request.phone(),
                request.supportLevel(), request.maxCapacity(), request.available());
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> deactivate(@PathVariable Long id) {
        technicians.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    record CreateTechnicianRequest(
            @NotBlank(message = "El nombre es obligatorio")
            @Size(max = 120, message = "El nombre no puede superar 120 caracteres") String fullName,
            @NotBlank(message = "El correo es obligatorio")
            @Email(message = "El correo no tiene un formato válido")
            @Size(max = 150, message = "El correo no puede superar 150 caracteres") String email,
            @Pattern(regexp = PHONE_REGEX, message = "El teléfono no tiene un formato válido") String phone,
            @NotBlank(message = "La contraseña es obligatoria")
            @Size(min = 8, max = 72, message = "La contraseña debe tener de 8 a 72 caracteres") String password,
            @Min(value = 1, message = "El nivel de soporte va de 1 a 3")
            @Max(value = 3, message = "El nivel de soporte va de 1 a 3") int supportLevel,
            @Min(value = 1, message = "La capacidad mínima es 1")
            @Max(value = 100, message = "La capacidad máxima es 100") int maxCapacity
    ) {
    }

    record UpdateTechnicianRequest(
            @NotBlank(message = "El nombre es obligatorio")
            @Size(max = 120, message = "El nombre no puede superar 120 caracteres") String fullName,
            @NotBlank(message = "El correo es obligatorio")
            @Email(message = "El correo no tiene un formato válido")
            @Size(max = 150, message = "El correo no puede superar 150 caracteres") String email,
            @Pattern(regexp = PHONE_REGEX, message = "El teléfono no tiene un formato válido") String phone,
            @Min(value = 1, message = "El nivel de soporte va de 1 a 3")
            @Max(value = 3, message = "El nivel de soporte va de 1 a 3") int supportLevel,
            @Min(value = 1, message = "La capacidad mínima es 1")
            @Max(value = 100, message = "La capacidad máxima es 100") int maxCapacity,
            boolean available
    ) {
    }
}
