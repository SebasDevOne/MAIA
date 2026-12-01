package com.maia.agent.application.exception;

public class UnknownAgentSettingException extends RuntimeException {

    public UnknownAgentSettingException(String key) {
        super("Clave de configuracion desconocida: " + key);
    }
}
