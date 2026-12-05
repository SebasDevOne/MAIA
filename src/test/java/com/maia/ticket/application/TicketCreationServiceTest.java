package com.maia.ticket.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.maia.shared.event.TicketCreatedEvent;
import com.maia.ticket.application.TicketCreationService.CreatedTicket;
import com.maia.ticket.application.TicketCreationService.InactiveRequesterException;
import com.maia.ticket.application.port.out.TicketCreationPort;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.context.ApplicationEventPublisher;

/** HU-04: verifica la creacion, el historial y la publicacion del evento. */
class TicketCreationServiceTest {

    private final TicketCreationPort tickets = mock(TicketCreationPort.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final TicketCreationService service = new TicketCreationService(tickets, events);

    @Test
    void recordsCreationBeforePublishingEvent() {
        CreatedTicket ticket = new CreatedTicket(7L, "TCK-000007", "NEW", "Titulo", "Descripcion");
        given(tickets.isActiveRequester(42L)).willReturn(true);
        given(tickets.insert(42L, "Titulo", "Descripcion")).willReturn(ticket);

        assertThat(service.create(42L, "Titulo", "Descripcion")).isEqualTo(ticket);
        InOrder order = inOrder(tickets, events);
        order.verify(tickets).isActiveRequester(42L);
        order.verify(tickets).insert(42L, "Titulo", "Descripcion");
        order.verify(tickets).recordCreation(7L, 42L);
        order.verify(events).publishEvent(new TicketCreatedEvent(7L));
    }

    @Test
    void refusesMissingRequesterWithoutPublishing() {
        given(tickets.isActiveRequester(42L)).willReturn(false);
        assertThatThrownBy(() -> service.create(42L, "Titulo", "Descripcion"))
                .isInstanceOf(InactiveRequesterException.class);
        verifyNoInteractions(events);
    }
}
