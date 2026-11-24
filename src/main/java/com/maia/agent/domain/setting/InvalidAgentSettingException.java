package com.maia.agent.domain.setting;

/** Valor de configuracion del agente fuera de tipo o de rango. */
public class InvalidAgentSettingException extends RuntimeException {

    public InvalidAgentSettingException(String message) {
        super(message);
    }
}
