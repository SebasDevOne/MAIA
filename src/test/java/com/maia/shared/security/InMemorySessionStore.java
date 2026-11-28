package com.maia.shared.security;

import com.maia.shared.security.session.SessionStore;
import com.maia.shared.security.session.StoredRefreshToken;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Doble de pruebas de SessionStore para los slices web, sin base de datos. */
class InMemorySessionStore implements SessionStore {

    private final Map<String, StoredRefreshToken> tokens = new HashMap<>();
    private final Set<Long> revoked = ConcurrentHashMap.newKeySet();

    @Override
    public synchronized void save(long userId, UUID sessionId, String tokenHash, Instant expiresAt) {
        tokens.put(tokenHash, new StoredRefreshToken(tokens.size() + 1L, userId, sessionId, expiresAt));
    }

    @Override
    public synchronized Optional<StoredRefreshToken> findByHash(String tokenHash) {
        return Optional.ofNullable(tokens.get(tokenHash));
    }

    @Override
    public boolean revoke(Long tokenId) {
        return revoked.add(tokenId);
    }

    @Override
    public synchronized void revokeSession(UUID sessionId) {
        tokens.values().stream().filter(t -> t.sessionId().equals(sessionId)).forEach(t -> revoked.add(t.id()));
    }

    @Override
    public synchronized void revokeAllOfUser(long userId) {
        tokens.values().stream().filter(t -> t.userId() == userId).forEach(t -> revoked.add(t.id()));
    }

    @Override
    public void deleteExpiredOfUser(long userId) {
    }

    @Override
    public synchronized boolean isActive(UUID sessionId) {
        return tokens.values().stream()
                .anyMatch(t -> t.sessionId().equals(sessionId) && !revoked.contains(t.id()));
    }
}
