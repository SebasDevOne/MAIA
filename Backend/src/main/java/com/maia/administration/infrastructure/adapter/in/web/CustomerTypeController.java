package com.maia.administration.infrastructure.adapter.in.web;

import com.maia.administration.application.port.in.ManageCustomerTypesUseCase;
import com.maia.administration.domain.model.CustomerType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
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

/** HU-23: tipos de cliente y su factor de prioridad. Solo ADMIN (SecurityConfig). */
@RestController
@RequestMapping("/api/administration/customer-types")
class CustomerTypeController {

    private final ManageCustomerTypesUseCase types;

    CustomerTypeController(ManageCustomerTypesUseCase types) {
        this.types = types;
    }

    @GetMapping
    List<CustomerType> findAll() {
        return types.findAll();
    }

    @GetMapping("/{id}")
    CustomerType findById(@PathVariable Long id) {
        return types.findById(id);
    }

    @PostMapping
    ResponseEntity<CustomerType> create(@Valid @RequestBody CustomerTypeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(types.create(request.name(), request.priorityFactor()));
    }

    @PutMapping("/{id}")
    CustomerType update(@PathVariable Long id, @Valid @RequestBody CustomerTypeRequest request) {
        return types.update(id, request.name(), request.priorityFactor());
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> deactivate(@PathVariable Long id) {
        types.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    record CustomerTypeRequest(
            @NotBlank(message = "El nombre es obligatorio")
            @Size(max = 30, message = "El nombre no puede superar 30 caracteres")
            @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_-]{1,29}$",
                    message = "El nombre admite letras, números, guion y guion bajo (2 a 30 caracteres)")
            String name,
            @NotNull(message = "El factor de prioridad es obligatorio")
            @DecimalMin(value = "0.01", message = "El factor debe ser mayor a 0")
            @DecimalMax(value = "1.50", message = "El factor máximo es 1.50")
            BigDecimal priorityFactor
    ) {
    }
}
