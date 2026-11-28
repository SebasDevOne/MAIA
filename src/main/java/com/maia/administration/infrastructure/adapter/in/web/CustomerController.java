package com.maia.administration.infrastructure.adapter.in.web;

import com.maia.administration.application.port.in.ManageCustomersUseCase;
import com.maia.administration.domain.model.Customer;
import jakarta.validation.Valid;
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

/** HU-23: clientes y su tipo. Solo ADMIN (SecurityConfig). */
@RestController
@RequestMapping("/api/administration/customers")
class CustomerController {

    private final ManageCustomersUseCase customers;

    CustomerController(ManageCustomersUseCase customers) {
        this.customers = customers;
    }

    @GetMapping
    List<Customer> findAll() {
        return customers.findAll();
    }

    @GetMapping("/{id}")
    Customer findById(@PathVariable Long id) {
        return customers.findById(id);
    }

    @PostMapping
    ResponseEntity<Customer> create(@Valid @RequestBody CustomerRequest request) {
        Customer customer = customers.create(request.name(), request.taxId(), request.customerTypeId());
        return ResponseEntity.status(HttpStatus.CREATED).body(customer);
    }

    @PutMapping("/{id}")
    Customer update(@PathVariable Long id, @Valid @RequestBody CustomerRequest request) {
        return customers.update(id, request.name(), request.taxId(), request.customerTypeId());
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> deactivate(@PathVariable Long id) {
        customers.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    /** customerTypeId es opcional: sin tipo, el agente aplica el factor neutro 1.00. */
    record CustomerRequest(
            @NotBlank(message = "El nombre es obligatorio")
            @Size(max = 150, message = "El nombre no puede superar 150 caracteres")
            String name,
            @Pattern(regexp = "^$|^[A-Za-z0-9][A-Za-z0-9.-]{2,19}$",
                    message = "La identificación admite de 3 a 20 caracteres: letras, números, punto o guion")
            String taxId,
            Long customerTypeId
    ) {
    }
}
