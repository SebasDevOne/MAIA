package com.maia.shared.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Datos opcionales del primer administrador que se crea al arrancar. */
@ConfigurationProperties("maia.security.bootstrap-admin")
public record BootstrapAdminProperties(String email, String password, String fullName) {

    public boolean isConfigured() {
        return email != null && !email.isBlank() && password != null && !password.isBlank();
    }
}
