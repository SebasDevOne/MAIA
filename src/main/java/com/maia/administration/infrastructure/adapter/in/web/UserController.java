package com.maia.administration.infrastructure.adapter.in.web;

import com.maia.administration.application.service.ManageUsersService;
import com.maia.administration.domain.model.UserSummary;
import com.maia.shared.security.CurrentUser;
import com.maia.shared.security.Role;
import com.maia.shared.web.PageParams;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** HU-03: usuarios y roles. Solo ADMIN (SecurityConfig). Las contrasenas nunca se devuelven. */
@RestController
@RequestMapping("/api/administration/users")
class UserController {

    private final ManageUsersService users;

    UserController(ManageUsersService users) {
        this.users = users;
    }

    @GetMapping
    ResponseEntity<List<UserSummary>> search(@RequestParam(required = false) Role role,
                                             @RequestParam(required = false) Boolean active,
                                             @RequestParam(required = false) String q,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        return users.search(role, active, q, new PageParams(page, size)).toResponse();
    }

    @GetMapping("/{id}")
    UserSummary findById(@PathVariable long id) {
        return users.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    UserSummary create(@Valid @RequestBody CreateUserRequest request) {
        return users.create(request.fullName(), request.email(), request.password(), request.role(),
                request.customerId());
    }

    @PutMapping("/{id}/role")
    UserSummary changeRole(@PathVariable long id, @Valid @RequestBody RoleRequest request,
                           Authentication authentication) {
        return users.changeRole(CurrentUser.from(authentication).id(), id, request.role(), request.customerId(),
                request.supportLevel(), request.maxCapacity());
    }

    @PutMapping("/{id}/customer")
    UserSummary moveToCustomer(@PathVariable long id, @Valid @RequestBody CustomerLinkRequest request) {
        return users.moveToCustomer(id, request.customerId());
    }

    @PutMapping("/{id}/active")
    UserSummary setActive(@PathVariable long id, @Valid @RequestBody ActiveRequest request,
                          Authentication authentication) {
        return users.setActive(CurrentUser.from(authentication).id(), id, request.active());
    }

    record CreateUserRequest(
            @NotBlank(message = "El nombre es obligatorio")
            @Size(max = 120, message = "El nombre no puede superar 120 caracteres")
            @Pattern(regexp = "^[^\\x00]*$", message = "El nombre no puede contener caracteres nulos")
            String fullName,
            @NotBlank(message = "El correo es obligatorio")
            @Size(max = 150, message = "El correo no puede superar 150 caracteres")
            @Pattern(regexp = "^\\s*[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\s*$",
                    message = "El correo no tiene un formato valido")
            String email,
            @NotBlank(message = "La contrasena es obligatoria")
            @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])(?=.*[!@#$%&*._-])[A-Za-z0-9!@#$%&*._-]{12,72}$",
                    message = "La contrasena debe tener de 12 a 72 caracteres con mayuscula, minuscula, numero y simbolo")
            String password,
            @NotNull(message = "El rol es obligatorio") Role role,
            Long customerId) {
    }

    record RoleRequest(
            @NotNull(message = "El rol es obligatorio") Role role,
            Long customerId,
            @Min(value = 1, message = "El nivel de soporte va de 1 a 3")
            @Max(value = 3, message = "El nivel de soporte va de 1 a 3") Integer supportLevel,
            @Min(value = 1, message = "La capacidad minima es 1")
            @Max(value = 100, message = "La capacidad maxima es 100") Integer maxCapacity) {
    }

    record CustomerLinkRequest(@NotNull(message = "El cliente es obligatorio") Long customerId) {
    }

    record ActiveRequest(@NotNull(message = "Indica si la cuenta queda activa") Boolean active) {
    }
}
