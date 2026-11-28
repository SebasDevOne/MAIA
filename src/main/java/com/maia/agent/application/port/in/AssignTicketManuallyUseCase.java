package com.maia.agent.application.port.in;

/** Un administrador asigna a mano un ticket que quedo en IN_TRIAGE despues de la revision humana. */
public interface AssignTicketManuallyUseCase {

    void assign(Long ticketId, Long technicianId, Long adminId);
}
