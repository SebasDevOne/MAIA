package com.maia.shared.security;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Limite de intentos fallidos de inicio de sesion dentro de una ventana de tiempo.
 * Por cuenta (correo + IP) frena el ataque a una clave; por IP frena probar muchos correos desde un mismo origen.
 */
@Validated
@ConfigurationProperties("maia.security.login-throttle")
public record LoginThrottleProperties(
        @Min(1) @DefaultValue("5") int maxFailuresPerAccount,
        @Min(1) @DefaultValue("50") int maxFailuresPerIp,
        @NotNull @DefaultValue("PT15M") Duration window,
        @Min(100) @DefaultValue("10000") int maxTrackedKeys) {
}
