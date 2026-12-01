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

/** Carga usuarios desde user_account + role. Un usuario o un rol inactivo queda deshabilitado. */
@Service
public class UserAccountDetailsService implements UserDetailsService, UserAccounts {

    private static final String SELECT_USER = """
            SELECT u.user_id, u.user_email, u.user_password_hash, u.user_active AS user_active,
                   r.role_name AS role_name, r.role_active AS role_active
            FROM user_account u
            JOIN role r ON r.role_id = u.role_id
            """;

    private final JdbcClient jdbcClient;

    public UserAccountDetailsService(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        return jdbcClient.sql(SELECT_USER + " WHERE lower(u.user_email) = lower(:email)")
                .param("email", email)
                .query(UserAccountDetailsService::toPrincipal)
                .optional()
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));
    }

    @Override
    public Optional<MaiaUserPrincipal> findById(long userId) {
        return jdbcClient.sql(SELECT_USER + " WHERE u.user_id = :userId")
                .param("userId", userId)
                .query(UserAccountDetailsService::toPrincipal)
                .optional();
    }

    private static MaiaUserPrincipal toPrincipal(ResultSet rs, int rowNum) throws SQLException {
        return new MaiaUserPrincipal(
                rs.getLong("user_id"),
                rs.getString("user_email"),
                rs.getString("user_password_hash"),
                rs.getBoolean("user_active") && rs.getBoolean("role_active"),
                rs.getString("role_name"),
                List.of(new SimpleGrantedAuthority("ROLE_" + rs.getString("role_name"))));
    }
}
