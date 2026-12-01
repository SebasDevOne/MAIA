package com.maia.ticket.domain.model;

import java.util.List;

/** Lo que el usuario actual puede hacer con el ticket, para que la interfaz no tenga que repetir las reglas. */
public record TicketActions(List<String> statuses, boolean canChangePriority, boolean canAssign, boolean canComment,
                            boolean canCommentInternally, boolean canUseSuggestions) {
}
