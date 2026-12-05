package com.maia.shared.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** HU-01: expone el registro publico de usuarios. */
@RestController
@RequestMapping("/api/auth")
public class RegistrationController {

    private final RegistrationService registration;

    public RegistrationController(RegistrationService registration) {
        this.registration = registration;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse register(@Valid @RequestBody RegistrationRequest request) {
        long id = registration.register(request.fullName(), request.email(), request.password());
        return new RegistrationResponse(id, request.email());
    }

    /** HU-01: valida nombre, correo y politica de contrasena para el registro. */
    public record RegistrationRequest(
            @NotBlank(message = "El nombre es obligatorio")
            @Size(max = 120, message = "El nombre debe tener como maximo 120 caracteres")
            @Pattern(regexp = "^[^\\x00]*$", message = "El nombre no debe contener caracteres nulos")
            String fullName,
            @NotBlank(message = "El correo es obligatorio")
            @Email(message = "El correo no es valido")
            @Pattern(regexp = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$", message = "El correo no es valido")
            @Pattern(regexp = "^[^\\x00]*$", message = "El correo no debe contener caracteres nulos")
            @Size(max = 150, message = "El correo debe tener como maximo 150 caracteres") String email,
            @NotBlank(message = "La contrasena es obligatoria")
            @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])(?=.*[!@#$%&*._-])"
                    + "[A-Za-z0-9!@#$%&*._-]{12,72}$",
                    message = "La contrasena debe tener de 12 a 72 caracteres e incluir mayuscula, "
                            + "minuscula, numero y simbolo !@#$%&*._-") String password) {

        public RegistrationRequest {
            fullName = fullName == null ? null : fullName.strip();
        }
    }

    public record RegistrationResponse(long id, String email) {
    }
}
