package com.maia.agent.application.port.out;

import com.maia.agent.domain.model.AssignmentEndReason;
import java.time.Instant;
import java.util.Optional;

/**
 * Asignaciones del ticket (ticket_assignment). Las del agente llevan decision_id; las manuales, assigned_by.
 */
public interface AssignmentPort {

    Optional<CurrentAssignment> findCurrent(Long ticketId);

    void create(Long ticketId, long technicianId, Long decisionId, Instant assignedAt);

    void createManual(Long ticketId, long technicianId, long assignedBy, Instant assignedAt);

    void close(Long assignmentId, Instant endedAt, AssignmentEndReason reason);

    record CurrentAssignment(Long id, long technicianId, Instant assignedAt) {
    }
}
