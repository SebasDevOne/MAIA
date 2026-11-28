package com.maia.shared.security.session;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refresh_token")
class RefreshTokenEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "refresh_token_id")
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "refresh_token_session_id", nullable = false, updatable = false)
    private UUID sessionId;

    @Column(name = "refresh_token_hash", nullable = false, updatable = false, length = 64)
    private String tokenHash;

    @Column(name = "refresh_token_expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "refresh_token_revoked_at")
    private Instant revokedAt;

    protected RefreshTokenEntity() {
    }

    RefreshTokenEntity(Long userId, UUID sessionId, String tokenHash, Instant expiresAt) {
        this.userId = userId;
        this.sessionId = sessionId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    Long getId() {
        return id;
    }

    Long getUserId() {
        return userId;
    }

    UUID getSessionId() {
        return sessionId;
    }

    Instant getExpiresAt() {
        return expiresAt;
    }
}
