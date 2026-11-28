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

    @Override
    public boolean isActiveRequester(long userId) {
        return jdbc.sql("""
                        SELECT EXISTS (
                            SELECT 1 FROM requester req
                            JOIN user_account u ON u.user_id = req.user_id
                            JOIN role r ON r.role_id = u.role_id
                            JOIN customer c ON c.customer_id = req.customer_id
                            WHERE req.user_id = :userId AND u.user_active AND r.role_active
                              AND r.role_name = 'CUSTOMER' AND c.customer_active
                        )
                        """)
                .param("userId", userId)
                .query(Boolean.class).single();
    }

    @Override
    public CreatedTicket insert(long userId, String title, String description) {
        return jdbc.sql("""
                        INSERT INTO ticket (requester_id, status_id, ticket_title, ticket_description)
                        VALUES (:userId, (SELECT ticket_status_id FROM ticket_status WHERE ticket_status_name = 'NEW'), :title, :description)
                        RETURNING ticket_id, ticket_code
                        """)
                .param("userId", userId)
                .param("title", title)
                .param("description", description)
                .query((rs, rowNum) -> new CreatedTicket(rs.getLong("ticket_id"), rs.getString("ticket_code"), "NEW",
                        title, description))
                .single();
    }

    @Override
    public void recordCreation(long ticketId, long userId) {
        jdbc.sql("""
                        INSERT INTO ticket_status_history (ticket_id, new_status_id, changed_by, ticket_status_history_reason)
                        VALUES (:ticketId, (SELECT ticket_status_id FROM ticket_status WHERE ticket_status_name = 'NEW'), :userId, 'Creacion')
                        """)
                .param("ticketId", ticketId)
                .param("userId", userId)
                .update();
    }
}
