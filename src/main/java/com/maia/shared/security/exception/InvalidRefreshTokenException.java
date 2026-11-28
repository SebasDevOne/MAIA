package com.maia.shared.security.exception;

/** El refresh token no existe, vencio, ya se uso o su usuario perdio el acceso. */
public class InvalidRefreshTokenException extends RuntimeException {

    public InvalidRefreshTokenException() {
        super("La sesion no es valida; inicia sesion de nuevo");
    }
}
