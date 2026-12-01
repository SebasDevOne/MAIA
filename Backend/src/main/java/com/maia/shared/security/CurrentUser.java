package com.maia.shared.security;

import com.maia.shared.error.ForbiddenException;
import java.util.Arrays;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

/** Quien hace la peticion: su id (subject del token) y su rol. Nunca sale de un parametro de la solicitud. */
public record CurrentUser(long id, Role role) {

    public static CurrentUser from(Authentication authentication) {
        Role role = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .flatMap(authority -> Arrays.stream(Role.values())
                        .filter(candidate -> authority.equals("ROLE_" + candidate.name())))
                .findFirst()
                .orElseThrow(() -> new ForbiddenException("El usuario no tiene un rol valido"));
        return new CurrentUser(Long.parseLong(authentication.getName()), role);
    }

    public boolean is(Role expected) {
        return role == expected;
    }

    /** ADMIN y SUPERVISOR ven y supervisan todos los tickets. */
    public boolean supervises() {
        return role == Role.ADMIN || role == Role.SUPERVISOR;
    }
}
