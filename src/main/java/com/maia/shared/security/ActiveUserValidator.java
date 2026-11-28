package com.maia.shared.security;

import java.util.List;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * La firma solo prueba que el token lo emitio MAIA. En cada peticion se comprueba ademas que el usuario siga
 * existiendo, activo y con el mismo rol, para que desactivarlo tenga efecto inmediato.
 */
class ActiveUserValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error NOT_ALLOWED =
            new OAuth2Error("invalid_token", "El usuario del token ya no tiene acceso", null);

    private final UserDetailsService users;

    ActiveUserValidator(UserDetailsService users) {
        this.users = users;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        String email = jwt.getClaimAsString(JwtTokenService.EMAIL_CLAIM);
        if (email == null) {
            return OAuth2TokenValidatorResult.failure(NOT_ALLOWED);
        }
        try {
            UserDetails user = users.loadUserByUsername(email);
            boolean allowed = user instanceof MaiaUserPrincipal principal
                    && principal.isEnabled()
                    && String.valueOf(principal.getUserId()).equals(jwt.getSubject())
                    && List.of(principal.getRoleName())
                    .equals(jwt.getClaimAsStringList(JwtTokenService.ROLES_CLAIM));
            return allowed ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(NOT_ALLOWED);
        } catch (UsernameNotFoundException ex) {
            return OAuth2TokenValidatorResult.failure(NOT_ALLOWED);
        }
    }
}
