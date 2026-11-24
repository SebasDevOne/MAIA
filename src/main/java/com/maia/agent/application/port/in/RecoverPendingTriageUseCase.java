package com.maia.agent.application.port.in;

/**
 * Red de seguridad del triage: retoma tickets que siguen en NEW por un evento perdido (caida, cola llena)
 * o por una transaccion fallida. Devuelve cuantos tickets intento procesar.
 */
public interface RecoverPendingTriageUseCase {

    int recover();
}
