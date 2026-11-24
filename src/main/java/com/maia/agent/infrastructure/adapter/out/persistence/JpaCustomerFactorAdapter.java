package com.maia.agent.infrastructure.adapter.out.persistence;

import com.maia.agent.application.port.out.CustomerFactorPort;
import com.maia.agent.domain.model.CustomerFactor;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Tuple;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class JpaCustomerFactorAdapter implements CustomerFactorPort {

    // LEFT JOIN: un cliente sin tipo devuelve nombre y factor nulos -> factor neutro
    private static final String FIND_FACTOR = """
            SELECT ct.name AS type_name, ct.priority_factor AS factor
            FROM ticket t
            JOIN requester r ON r.user_id = t.requester_id
            JOIN customer c ON c.id = r.customer_id
            LEFT JOIN customer_type ct ON ct.id = c.customer_type_id
            WHERE t.id = :ticketId
            """;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional(readOnly = true)
    public CustomerFactor findForTicket(Long ticketId) {
        @SuppressWarnings("unchecked")
        List<Tuple> rows = entityManager.createNativeQuery(FIND_FACTOR, Tuple.class)
                .setParameter("ticketId", ticketId)
                .getResultList();
        if (rows.isEmpty()) {
            return CustomerFactor.neutral();
        }
        Tuple row = rows.getFirst();
        return CustomerFactor.of(row.get("type_name", String.class), row.get("factor", BigDecimal.class));
    }
}
