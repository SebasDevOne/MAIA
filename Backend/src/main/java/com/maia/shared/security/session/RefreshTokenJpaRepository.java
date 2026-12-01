package com.maia.shared.security.session;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface RefreshTokenJpaRepository extends JpaRepository<RefreshTokenEntity, Long> {

    Optional<RefreshTokenEntity> findByTokenHash(String tokenHash);

    boolean existsBySessionIdAndRevokedAtIsNullAndExpiresAtAfter(UUID sessionId, Instant now);

    @Modifying
    @Query("UPDATE RefreshTokenEntity t SET t.revokedAt = :now WHERE t.id = :id AND t.revokedAt IS NULL")
    int revoke(@Param("id") Long id, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE RefreshTokenEntity t SET t.revokedAt = :now "
            + "WHERE t.sessionId = :sessionId AND t.revokedAt IS NULL")
    int revokeSession(@Param("sessionId") UUID sessionId, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE RefreshTokenEntity t SET t.revokedAt = :now WHERE t.userId = :userId AND t.revokedAt IS NULL")
    int revokeAllOfUser(@Param("userId") Long userId, @Param("now") Instant now);

    @Modifying
    @Query("DELETE FROM RefreshTokenEntity t WHERE t.userId = :userId AND t.expiresAt < :now")
    void deleteExpiredOfUser(@Param("userId") Long userId, @Param("now") Instant now);
}
