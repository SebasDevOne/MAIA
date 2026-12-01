package com.maia.ticket.application.port.in;

import com.maia.ticket.domain.model.MyTicket;
import java.util.List;

/** HU-05: el usuario consulta el estado de sus propios tickets. */
public interface ListMyTicketsUseCase {

    int MAX_PAGE_SIZE = 100;

    /** Solo los tickets activos del solicitante, del mas reciente al mas antiguo; status es un filtro opcional. */
    List<MyTicket> list(Long requesterId, String status, int page, int size);

    /** Total de tickets que cumplen el mismo filtro, para paginar. */
    long count(Long requesterId, String status);
}
