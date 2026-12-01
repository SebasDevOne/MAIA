package com.maia.shared.security.session;

/** Respuesta del inicio de sesion y de la renovacion. Los tiempos van en segundos. */
public record TokenResponse(String accessToken, String tokenType, long expiresIn, String refreshToken,
                            long refreshExpiresIn) {
}
