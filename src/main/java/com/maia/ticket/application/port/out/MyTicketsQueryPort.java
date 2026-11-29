package com.maia.ticket.application.port.out;

import com.maia.ticket.domain.model.MyTicket;
import java.util.List;

public interface MyTicketsQueryPort {

    List<MyTicket> findActiveByRequester(Long requesterId, String statusOrNull, int limit, int offset);

    long countActiveByRequester(Long requesterId, String statusOrNull);
}
