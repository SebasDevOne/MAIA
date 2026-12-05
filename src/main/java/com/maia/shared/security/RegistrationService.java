package com.maia.shared.security;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrationService {

    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;

    public RegistrationService(JdbcClient jdbc, PasswordEncoder passwords) {
        this.jdbc = jdbc;
        this.passwords = passwords;
    }

    /** HU-01: crea usuario con hash, cliente STANDARD y solicitante en una transaccion. */
    @Transactional
    public long register(String fullName, String email, String password) {
        Long roleId = jdbc.sql("SELECT id FROM role WHERE name = 'CUSTOMER' AND active")
                .query(Long.class).single();
        Long customerTypeId = jdbc.sql("SELECT id FROM customer_type WHERE name = 'STANDARD' AND active")
                .query(Long.class).single();
        Long userId = jdbc.sql("""
                        INSERT INTO app_user (role_id, full_name, email, password_hash)
                        VALUES (:roleId, :fullName, :email, :passwordHash)
                        ON CONFLICT (lower(email)) DO NOTHING
                        RETURNING id
                        """)
                .param("roleId", roleId)
                .param("fullName", fullName)
                .param("email", email)
                .param("passwordHash", passwords.encode(password))
                .query(Long.class).optional()
                .orElseThrow(DuplicateEmailException::new);
        Long customerId = jdbc.sql("""
                        INSERT INTO customer (customer_type_id, name)
                        VALUES (:typeId, :name) RETURNING id
                        """)
                .param("typeId", customerTypeId)
                .param("name", fullName)
                .query(Long.class).single();
        jdbc.sql("INSERT INTO requester (user_id, customer_id) VALUES (:userId, :customerId)")
                .param("userId", userId)
                .param("customerId", customerId)
                .update();
        return userId;
    }

    public static class DuplicateEmailException extends RuntimeException {
        public DuplicateEmailException() {
            super("El correo ya esta registrado");
        }
    }
}
