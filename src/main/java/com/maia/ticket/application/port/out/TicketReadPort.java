package com.maia.ticket.application.port.out;

import com.maia.shared.web.PageParams;
import com.maia.shared.web.Paged;
import com.maia.ticket.domain.model.TicketComment;
import com.maia.ticket.domain.model.TicketDetail;
import com.maia.ticket.domain.model.TicketFilter;
import com.maia.ticket.domain.model.TicketHistoryEntry;
import com.maia.ticket.domain.model.TicketSummary;
import java.util.List;
import java.util.Optional;

public interface TicketReadPort {

    Paged<TicketSummary> search(TicketFilter filter, PageParams page);

    /** Solo tickets activos. */
    Optional<TicketDetail> findActive(long ticketId);

    List<TicketHistoryEntry> history(long ticketId);

    List<TicketComment> comments(long ticketId, boolean includeInternal);
}
