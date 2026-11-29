package com.maia.ticket.infrastructure.adapter.in.web;

import com.maia.shared.web.Paged;
import com.maia.ticket.application.port.in.ListMyTicketsUseCase;
import com.maia.ticket.domain.model.MyTicket;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * HU-05: "mis tickets". El id del usuario sale del token (subject), nunca de un parametro, asi que nadie puede
 * consultar los tickets de otra persona. Requiere token valido (regla por defecto de SecurityConfig).
 */
@RestController
@RequestMapping("/api/tickets/mine")
public class MyTicketsController {

    private final ListMyTicketsUseCase myTickets;

    MyTicketsController(ListMyTicketsUseCase myTickets) {
        this.myTickets = myTickets;
    }

    @GetMapping
    ResponseEntity<List<MyTicket>> list(@AuthenticationPrincipal Jwt jwt,
                        @RequestParam(required = false) String status,
                        @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "20") int size) {
        Long requesterId = Long.valueOf(jwt.getSubject());
        List<MyTicket> items = myTickets.list(requesterId, status, page, size);
        return new Paged<>(items, myTickets.count(requesterId, status)).toResponse();
    }
}
