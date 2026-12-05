package com.maia.shared.security;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Carga usuarios desde app_user + role. Un usuario o un rol inactivo queda deshabilitado. */
@Service
public class AppUserDetailsService implements UserDetailsService {

    private static final String FIND_BY_EMAIL = """
            SELECT u.id, u.email, u.password_hash, u.active AS user_active,
                    r.name AS role_name, r.active AS role_active
            FROM app_user u
            JOIN role r ON r.id = u.role_id
            WHERE lower(u.email) = lower(:email)
            """;

    private final JdbcClient jdbcClient;

    public AppUserDetailsService(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        return jdbcClient.sql(FIND_BY_EMAIL)
                .param("email", email)
                .query((rs, rowNum) -> new MaiaUserPrincipal(
                        rs.getLong("id"),
                        rs.getString("email"),
                        rs.getString("password_hash"),
                        rs.getBoolean("user_active") && rs.getBoolean("role_active"),
                        rs.getString("role_name"),
                        List.of(new SimpleGrantedAuthority("ROLE_" + rs.getString("role_name")))))
                .optional()
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));
    }
}
