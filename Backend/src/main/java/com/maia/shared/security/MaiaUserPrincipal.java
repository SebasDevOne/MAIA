package com.maia.shared.security;

import java.util.Collection;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

/** Usuario autenticado de MAIA: agrega el id de user_account y su rol al usuario estandar de Spring. */
public class MaiaUserPrincipal extends User {

    private final Long userId;
    private final String roleName;

    public MaiaUserPrincipal(Long userId, String email, String passwordHash, boolean enabled,
                             String roleName, Collection<? extends GrantedAuthority> authorities) {
        super(email, passwordHash, enabled, true, true, true, authorities);
        this.userId = userId;
        this.roleName = roleName;
    }

    public Long getUserId() {
        return userId;
    }

    public String getRoleName() {
        return roleName;
    }
}
