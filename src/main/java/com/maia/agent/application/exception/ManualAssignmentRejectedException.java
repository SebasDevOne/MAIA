package com.maia.agent.application.exception;

/** El ticket o el tecnico no estan en condiciones para la asignacion manual. */
public class ManualAssignmentRejectedException extends RuntimeException {

    public ManualAssignmentRejectedException(String message) {
        super(message);
    }
}
