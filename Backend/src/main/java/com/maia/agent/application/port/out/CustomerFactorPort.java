package com.maia.agent.application.port.out;

import com.maia.agent.domain.model.CustomerFactor;

/** HU-24: factor del tipo de cliente del solicitante del ticket (ticket -> requester -> customer -> customer_type). */
public interface CustomerFactorPort {

    CustomerFactor findForTicket(Long ticketId);
}
