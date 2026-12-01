package com.maia.shared.security;

import com.maia.shared.error.NotFoundException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Datos de la persona que inicio sesion, para que el cliente no tenga que deducirlos del token. */
@RestController
@RequestMapping("/api/me")
class MeController {

    private final JdbcClient jdbc;

    MeController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    Profile me(Authentication authentication) {
        return jdbc.sql("""
                        SELECT u.user_id, u.user_full_name, u.user_email, u.user_phone, r.role_name,
                               c.customer_id, c.customer_name
                        FROM user_account u
                        JOIN role r ON r.role_id = u.role_id
                        LEFT JOIN requester rq ON rq.user_id = u.user_id AND r.role_name = 'CUSTOMER'
                        LEFT JOIN customer c ON c.customer_id = rq.customer_id
                        WHERE u.user_id = :id
                        """)
                .param("id", CurrentUser.from(authentication).id())
                .query((rs, row) -> {
                    long customerId = rs.getLong("customer_id");
                    Long customer = rs.wasNull() ? null : customerId;
                    return new Profile(rs.getLong("user_id"), rs.getString("user_full_name"),
                            rs.getString("user_email"), rs.getString("user_phone"),
                            Role.valueOf(rs.getString("role_name")), customer, rs.getString("customer_name"));
                })
                .optional()
                .orElseThrow(() -> new NotFoundException("El usuario ya no existe"));
    }

    record Profile(long id, String fullName, String email, String phone, Role role, Long customerId,
                   String customerName) {
    }
}
