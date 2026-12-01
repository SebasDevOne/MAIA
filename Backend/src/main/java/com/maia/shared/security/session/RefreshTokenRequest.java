package com.maia.shared.security.session;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cuerpo de la renovacion y del cierre de sesion. */
public record RefreshTokenRequest(@NotBlank @Size(max = 128) String refreshToken) {
}
