package com.maia.agent.application.exception;

import com.maia.shared.error.ConflictException;

/** El ticket o el tecnico no estan en condiciones para la asignacion manual. */
public class ManualAssignmentRejectedException extends ConflictException {

    public ManualAssignmentRejectedException(String message) {
        super(message);
    }
}
