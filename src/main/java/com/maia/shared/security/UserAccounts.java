package com.maia.shared.security;

import java.util.Optional;

/** Busqueda de usuarios por id, para renovar sesiones. */
public interface UserAccounts {

    Optional<MaiaUserPrincipal> findById(long userId);
}
