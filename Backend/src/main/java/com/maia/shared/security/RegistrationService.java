package com.maia.shared.security;

import com.maia.shared.security.exception.DuplicateEmailException;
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

    @Transactional
    public long register(String fullName, String email, String password) {
        Long roleId = jdbc.sql("SELECT role_id FROM role WHERE role_name = 'CUSTOMER' AND role_active")
                .query(Long.class).single();
        Long customerTypeId = jdbc.sql("SELECT customer_type_id FROM customer_type WHERE customer_type_name = 'STANDARD' AND customer_type_active")
                .query(Long.class).single();
        Long userId = jdbc.sql("""
                        INSERT INTO user_account (role_id, user_full_name, user_email, user_password_hash)
                        VALUES (:roleId, :fullName, :email, :passwordHash)
                        ON CONFLICT (lower(user_email)) DO NOTHING
                        RETURNING user_id
                        """)
                .param("roleId", roleId)
                .param("fullName", fullName)
                .param("email", email)
                .param("passwordHash", passwords.encode(password))
                .query(Long.class).optional()
                .orElseThrow(DuplicateEmailException::new);
        Long customerId = jdbc.sql("""
                        INSERT INTO customer (customer_type_id, customer_name)
                        VALUES (:typeId, :name) RETURNING customer_id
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
}
