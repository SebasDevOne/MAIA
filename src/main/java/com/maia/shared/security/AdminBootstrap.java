package com.maia.shared.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Crea el primer ADMIN desde el .env para poder entrar a una instalacion nueva. */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final BootstrapAdminProperties properties;
    private final JdbcClient jdbcClient;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrap(BootstrapAdminProperties properties, JdbcClient jdbcClient, PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.jdbcClient = jdbcClient;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isConfigured()) {
            return;
        }
        // Una sola sentencia: idempotente y segura si arrancan varias instancias a la vez
        int inserted = jdbcClient.sql("""
                        INSERT INTO user_account (role_id, user_full_name, user_email, user_password_hash)
                        SELECT r.role_id, :fullName, :email, :passwordHash
                        FROM role r
                        WHERE r.role_name = 'ADMIN'
                          AND NOT EXISTS (SELECT 1 FROM user_account u WHERE lower(u.user_email) = lower(:email))
                        ON CONFLICT DO NOTHING
                        """)
                .param("fullName", properties.fullName())
                .param("email", properties.email())
                .param("passwordHash", passwordEncoder.encode(properties.password()))
                .update();
        if (inserted > 0) {
            log.info("Administrador inicial creado: {}", properties.email());
        }
    }
}
