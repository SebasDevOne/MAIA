package com.maia.shared.security;

import org.springframework.boot.context.properties.bind.DefaultValue;
import jakarta.validation.constraints.AssertFalse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Configuracion del token JWT emitido por MAIA. */
@Validated
@ConfigurationProperties("maia.security.jwt")
public record JwtProperties(
        @NotBlank(message = "MAIA_JWT_SECRET es obligatorio")
        @Size(min = 32, message = "MAIA_JWT_SECRET debe tener al menos 32 caracteres")
        String secret,
        @NotBlank String issuer,
        @NotNull Duration ttl,
        @NotNull @DefaultValue("P7D") Duration refreshTtl) {

    /** El valor de ejemplo es publico: con el cualquiera podria firmar tokens. */
    @AssertFalse(message = "MAIA_JWT_SECRET sigue con el valor de ejemplo; genera uno propio")
    public boolean isExampleSecret() {
        return secret != null && secret.startsWith("cambia-esto");
    }
}
