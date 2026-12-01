package com.maia.shared.security.session;

import java.time.Instant;
import java.util.UUID;

/** Refresh token tal como esta guardado (sin el valor original, que nunca se almacena). */
public record StoredRefreshToken(Long id, long userId, UUID sessionId, Instant expiresAt) {
}
