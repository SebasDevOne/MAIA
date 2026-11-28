package com.maia.shared.security;

import java.util.Optional;
import java.sql.SQLException;
import java.sql.ResultSet;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Carga usuarios desde app_user + role. Un usuario o un rol inactivo queda deshabilitado. */
@Service
public class AppUserDetailsService implements UserDetailsService, UserAccounts {

    private static final String SELECT_USER = """
            SELECT u.id, u.email, u.password_hash, u.active AS user_active,
                   r.name AS role_name, r.active AS role_active
            FROM app_user u
            JOIN role r ON r.id = u.role_id
            """;

    private final JdbcClient jdbcClient;

    public AppUserDetailsService(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        return jdbcClient.sql(SELECT_USER + " WHERE lower(u.email) = lower(:email)")
                .param("email", email)
                .query(AppUserDetailsService::toPrincipal)
                .optional()
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));
    }

    @Override
    public Optional<MaiaUserPrincipal> findById(long userId) {
        return jdbcClient.sql(SELECT_USER + " WHERE u.id = :userId")
                .param("userId", userId)
                .query(AppUserDetailsService::toPrincipal)
                .optional();
    }

    private static MaiaUserPrincipal toPrincipal(ResultSet rs, int rowNum) throws SQLException {
        return new MaiaUserPrincipal(
                rs.getLong("id"),
                rs.getString("email"),
                rs.getString("password_hash"),
                rs.getBoolean("user_active") && rs.getBoolean("role_active"),
                rs.getString("role_name"),
                List.of(new SimpleGrantedAuthority("ROLE_" + rs.getString("role_name"))));
    }
}
