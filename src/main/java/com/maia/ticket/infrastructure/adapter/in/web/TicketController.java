package com.maia.ticket.infrastructure.adapter.in.web;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.maia.ticket.application.TicketCreationService;
import com.maia.ticket.application.TicketCreationService.CreatedTicket;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** HU-04: permite a CUSTOMER crear tickets usando el sub del JWT como identidad. */
@RestController
@RequestMapping("/api/tickets")
@PreAuthorize("hasRole('CUSTOMER')")
public class TicketController {

    private final TicketCreationService tickets;

    public TicketController(TicketCreationService tickets) {
        this.tickets = tickets;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedTicket create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateTicketRequest request) {
        long userId;
        try {
            userId = Long.parseLong(jwt.getSubject());
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token invalido");
        }
        return tickets.create(userId, request.title(), request.description());
    }

    /** HU-04: normaliza y valida titulo de 5 a 120 y descripcion de 10 a 5000 caracteres. */
    public record CreateTicketRequest(
            @NotBlank(message = "El titulo es obligatorio")
            @Pattern(regexp = "^[^\\x00]{5,120}$",
                    message = "El titulo debe tener entre 5 y 120 caracteres y no contener caracteres nulos")
            String title,
            @NotBlank(message = "La descripcion es obligatoria")
            @Pattern(regexp = "^[^\\x00]{10,5000}$",
                    message = "La descripcion debe tener entre 10 y 5000 caracteres y no contener caracteres nulos")
            String description) {

        public CreateTicketRequest {
            title = title == null ? null : title.strip();
            description = description == null ? null : description.strip();
        }

        public String getDescription() {
            return description;
        }
    }
}
