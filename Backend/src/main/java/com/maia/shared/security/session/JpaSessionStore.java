package com.maia.shared.security.session;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class JpaSessionStore implements SessionStore {

    private final RefreshTokenJpaRepository repository;
    private final Clock clock;

    JpaSessionStore(RefreshTokenJpaRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void save(long userId, UUID sessionId, String tokenHash, Instant expiresAt) {
        repository.save(new RefreshTokenEntity(userId, sessionId, tokenHash, expiresAt));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<StoredRefreshToken> findByHash(String tokenHash) {
        return repository.findByTokenHash(tokenHash)
                .map(t -> new StoredRefreshToken(t.getId(), t.getUserId(), t.getSessionId(), t.getExpiresAt()));
    }

    @Override
    @Transactional
    public boolean revoke(Long tokenId) {
        return repository.revoke(tokenId, clock.instant()) > 0;
    }

    @Override
    @Transactional
    public void revokeSession(UUID sessionId) {
        // Se repite hasta no encontrar nada: una renovacion simultanea puede insertar un token mientras tanto
        while (repository.revokeSession(sessionId, clock.instant()) > 0) {
        }
    }

    @Override
    @Transactional
    public void revokeAllOfUser(long userId) {
        while (repository.revokeAllOfUser(userId, clock.instant()) > 0) {
        }
    }

    @Override
    @Transactional
    public void deleteExpiredOfUser(long userId) {
        repository.deleteExpiredOfUser(userId, clock.instant());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isActive(UUID sessionId) {
        return repository.existsBySessionIdAndRevokedAtIsNullAndExpiresAtAfter(sessionId, clock.instant());
    }
}
