package com.maia.shared.security.exception;

import java.time.Duration;

/** Se superaron los intentos permitidos; {@code retryAfter} es lo que falta para que venza la ventana. */
public class LoginThrottledException extends RuntimeException {

    private final Duration retryAfter;

    public LoginThrottledException(Duration retryAfter) {
        super("Demasiados intentos de inicio de sesion");
        this.retryAfter = retryAfter;
    }

    public Duration retryAfter() {
        return retryAfter;
    }
}
