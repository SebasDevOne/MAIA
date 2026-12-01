package com.maia.shared.security.session;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Persistencia de los refresh tokens. Una sesion agrupa los tokens que salen de un mismo inicio de sesion. */
public interface SessionStore {

    void save(long userId, UUID sessionId, String tokenHash, Instant expiresAt);

    Optional<StoredRefreshToken> findByHash(String tokenHash);

    /** Revoca un token que todavia no lo estaba. False: ya se habia usado o revocado. */
    boolean revoke(Long tokenId);

    void revokeSession(UUID sessionId);

    void revokeAllOfUser(long userId);

    void deleteExpiredOfUser(long userId);

    /** True mientras la sesion tenga un token sin revocar ni vencer. */
    boolean isActive(UUID sessionId);
}
