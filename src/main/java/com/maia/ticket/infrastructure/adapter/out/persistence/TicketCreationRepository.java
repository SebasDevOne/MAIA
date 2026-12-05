package com.maia.ticket.infrastructure.adapter.out.persistence;

import com.maia.ticket.application.TicketCreationService.CreatedTicket;
import com.maia.ticket.application.port.out.TicketCreationPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class TicketCreationRepository implements TicketCreationPort {

    private final JdbcClient jdbc;

    public TicketCreationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** HU-04: verifica el solicitante vinculado y que usuario, rol y cliente esten activos. */
    @Override
    public boolean isActiveRequester(long userId) {
        return jdbc.sql("""
                        SELECT EXISTS (
                            SELECT 1 FROM requester req
                            JOIN app_user u ON u.id = req.user_id
                            JOIN role r ON r.id = u.role_id
                            JOIN customer c ON c.id = req.customer_id
                            WHERE req.user_id = :userId AND u.active AND r.active
                              AND r.name = 'CUSTOMER' AND c.active
                        )
                        """)
                .param("userId", userId)
                .query(Boolean.class).single();
    }

    /** HU-04: inserta el ticket en el estado inicial NEW. */
    @Override
    public CreatedTicket insert(long userId, String title, String description) {
        return jdbc.sql("""
                        INSERT INTO ticket (requester_id, status_id, title, description)
                        VALUES (:userId, (SELECT id FROM ticket_status WHERE name = 'NEW'), :title, :description)
                        RETURNING id, code
                        """)
                .param("userId", userId)
                .param("title", title)
                .param("description", description)
                .query((rs, rowNum) -> new CreatedTicket(rs.getLong("id"), rs.getString("code"), "NEW",
                        title, description))
                .single();
    }

    /** HU-04: registra la creacion en el historial con el solicitante como autor. */
    @Override
    public void recordCreation(long ticketId, long userId) {
        jdbc.sql("""
                        INSERT INTO ticket_status_history (ticket_id, new_status_id, changed_by, reason)
                        VALUES (:ticketId, (SELECT id FROM ticket_status WHERE name = 'NEW'), :userId, 'Creacion')
                        """)
                .param("ticketId", ticketId)
                .param("userId", userId)
                .update();
    }
}
