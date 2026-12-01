package com.maia.shared.security.session;

import com.maia.shared.security.JwtProperties;
import com.maia.shared.security.JwtTokenService;
import com.maia.shared.security.MaiaUserPrincipal;
import com.maia.shared.security.UserAccounts;
import com.maia.shared.security.exception.InvalidRefreshTokenException;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Abre, renueva y cierra sesiones. */
@Service
public class SessionService {

    private final SessionStore store;
    private final UserAccounts accounts;
    private final JwtTokenService tokens;
    private final JwtProperties properties;
    private final Clock clock;

    public SessionService(SessionStore store, UserAccounts accounts, JwtTokenService tokens, JwtProperties properties,
                          Clock clock) {
        this.store = store;
        this.accounts = accounts;
        this.tokens = tokens;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public TokenResponse open(MaiaUserPrincipal user) {
        store.deleteExpiredOfUser(user.getUserId());
        return issue(user, UUID.randomUUID());
    }

    /**
     * Cambia un refresh token por un par nuevo; el anterior deja de servir. Si llega uno ya usado, alguien mas lo
     * tiene: se cierra toda la sesion. Esas revocaciones se confirman aunque se lance la excepcion.
     */
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public TokenResponse refresh(String refreshToken) {
        StoredRefreshToken stored = store.findByHash(RefreshTokenCodec.hash(refreshToken))
                .orElseThrow(InvalidRefreshTokenException::new);
        if (!store.revoke(stored.id())) {
            store.revokeSession(stored.sessionId());
            throw new InvalidRefreshTokenException();
        }
        if (!stored.expiresAt().isAfter(clock.instant())) {
            throw new InvalidRefreshTokenException();
        }
        MaiaUserPrincipal user = accounts.findById(stored.userId())
                .filter(MaiaUserPrincipal::isEnabled)
                .orElseThrow(InvalidRefreshTokenException::new);
        return issue(user, stored.sessionId());
    }

    /** Cierra la sesion del token recibido. Con un token desconocido no hace nada. */
    @Transactional
    public void close(String refreshToken) {
        store.findByHash(RefreshTokenCodec.hash(refreshToken))
                .ifPresent(stored -> store.revokeSession(stored.sessionId()));
    }

    @Transactional
    public void closeAll(long userId) {
        store.revokeAllOfUser(userId);
    }

    private TokenResponse issue(MaiaUserPrincipal user, UUID sessionId) {
        String refreshToken = RefreshTokenCodec.newToken();
        store.save(user.getUserId(), sessionId, RefreshTokenCodec.hash(refreshToken),
                clock.instant().plus(properties.refreshTtl()));
        JwtTokenService.IssuedToken access = tokens.issue(user, sessionId);
        return new TokenResponse(access.value(), "Bearer", access.expiresInSeconds(), refreshToken,
                properties.refreshTtl().toSeconds());
    }
}
