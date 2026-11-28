package com.maia.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.maia.agent.application.port.out.CustomerFactorPort;
import com.maia.agent.domain.model.CustomerFactor;
import com.maia.agent.support.AbstractAgentIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

/** HU-24 contra Postgres real: lectura del factor y restriccion de tope en customer_type. */
class CustomerFactorIT extends AbstractAgentIT {

    @Autowired
    private CustomerFactorPort customerFactorPort;

    @Test
    void readsFactorOfRequesterCustomerType() {
        long ticket = data.newTicket(data.requester(data.customer("ACME", "CRITICAL")), "Caida total");

        CustomerFactor factor = customerFactorPort.findForTicket(ticket);

        assertThat(factor.value()).isEqualByComparingTo("1.50");
        assertThat(factor.customerTypeName()).isEqualTo("CRITICAL");
    }

    @Test
    void customerWithoutTypeYieldsNeutralFactor() {
        long ticket = data.newTicket(data.requester(data.customer("Sin tipo SAS", null)), "Duda");

        assertThat(customerFactorPort.findForTicket(ticket).value()).isEqualByComparingTo("1.00");
        assertThat(customerFactorPort.findForTicket(ticket).comesFromCustomerType()).isFalse();
    }

    @Test
    void schemaRejectsFactorsAboveTheMaximumCoveredByPriorityRanges() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO customer_type (customer_type_name, customer_type_priority_factor) VALUES ('VIP', 2.00)"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
