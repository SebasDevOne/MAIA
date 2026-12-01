package com.maia.ticket.application.service;

import com.maia.ticket.application.port.in.ListMyTicketsUseCase;
import com.maia.ticket.application.port.out.MyTicketsQueryPort;
import com.maia.ticket.domain.model.MyTicket;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public class ListMyTicketsService implements ListMyTicketsUseCase {

    private static final Pattern STATUS = Pattern.compile("^[A-Z_]{1,30}$");

    private final MyTicketsQueryPort tickets;

    public ListMyTicketsService(MyTicketsQueryPort tickets) {
        this.tickets = tickets;
    }

    @Override
    public List<MyTicket> list(Long requesterId, String status, int page, int size) {
        if (requesterId == null) {
            throw new IllegalArgumentException("No se pudo identificar al usuario");
        }
        if (page < 0) {
            throw new IllegalArgumentException("La página no puede ser negativa");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("El tamaño de página debe estar entre 1 y " + MAX_PAGE_SIZE);
        }
        String normalized = normalize(status);
        return tickets.findActiveByRequester(requesterId, normalized, size, page * size);
    }

    @Override
    public long count(Long requesterId, String status) {
        return tickets.countActiveByRequester(requesterId, normalize(status));
    }

    private static String normalize(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if (!STATUS.matcher(normalized).matches()) {
            throw new IllegalArgumentException("El estado solo admite letras y guion bajo");
        }
        return normalized;
    }
}
