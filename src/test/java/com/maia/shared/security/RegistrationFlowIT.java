package com.maia.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.maia.agent.support.AbstractAgentIT;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

class RegistrationFlowIT extends AbstractAgentIT {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private PasswordEncoder passwords;

    @Test
    void createsCustomerRequesterAndHashAndCanLogIn() throws Exception {
        mvc.perform(register("ana@example.com"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("ana@example.com"));
        Map<String, Object> row = jdbc.queryForMap("""
                SELECT u.user_password_hash, r.role_name AS role, ct.customer_type_name AS customer_type, c.customer_name AS customer_name
                FROM user_account u JOIN role r ON r.role_id = u.role_id
                JOIN requester req ON req.user_id = u.user_id
                JOIN customer c ON c.customer_id = req.customer_id
                JOIN customer_type ct ON ct.customer_type_id = c.customer_type_id
                WHERE u.user_email = 'ana@example.com'
                """);
        assertThat(row.get("role")).isEqualTo("CUSTOMER");
        assertThat(row.get("customer_type")).isEqualTo("STANDARD");
        assertThat(row.get("customer_name")).isEqualTo("Ana");
        assertThat(passwords.matches("Contrasena1!", row.get("user_password_hash").toString())).isTrue();
        assertThat(row.get("user_password_hash")).isNotEqualTo("Contrasena1!");

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@example.com\",\"password\":\"Contrasena1!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void rejectsCaseInsensitiveDuplicateWithoutCreatingAnotherCustomer() throws Exception {
        mvc.perform(register("ana@example.com")).andExpect(status().isCreated());
        mvc.perform(register("ANA@example.com")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.email[0]").value("El correo ya esta registrado"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_account", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM customer", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM requester", Integer.class)).isEqualTo(1);
    }

    private org.springframework.test.web.servlet.RequestBuilder register(String email) {
        return post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Ana\",\"email\":\"" + email + "\",\"password\":\"Contrasena1!\"}");
    }
}
