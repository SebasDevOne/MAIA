package com.maia.shared.security;

import com.maia.shared.security.session.SessionStore;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.maia.shared.config.ClockConfig;
import com.maia.shared.security.exception.DuplicateEmailException;
import com.maia.shared.web.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = RegistrationController.class)
@Import({SecurityConfig.class, ClockConfig.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties({JwtProperties.class, LoginThrottleProperties.class})
@ActiveProfiles("test")
class RegistrationControllerTest {

    @MockitoBean
    private SessionStore sessionStore;

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private RegistrationService registration;
    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void registersWithoutAuthentication() throws Exception {
        given(registration.register("Ana", "ana@example.com", "Contrasena1!")).willReturn(42L);
        mvc.perform(request(" Ana ", "ana@example.com", "Contrasena1!"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.email").value("ana@example.com"));
    }

    @Test
    void duplicateEmailReturnsFieldError() throws Exception {
        given(registration.register(anyString(), anyString(), anyString())).willThrow(new DuplicateEmailException());
        mvc.perform(request("Ana", "ANA@example.com", "Contrasena1!"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.email[0]").value("El correo ya esta registrado"));
    }

    @Test
    void reportsInvalidFields() throws Exception {
        mvc.perform(request(" ", "incorrecto", "corta"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fullName").isArray())
                .andExpect(jsonPath("$.errors.email").isArray())
                .andExpect(jsonPath("$.errors.password").isArray());
        verifyNoInteractions(registration);
    }

    @Test
    void rejectsPasswordBeyondBcryptLimit() throws Exception {
        mvc.perform(request("Ana", "ana@example.com", "Ab1!" + "x".repeat(69)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").isArray());
        verifyNoInteractions(registration);
    }

    @Test
    void acceptsPasswordAtBcryptLimit() throws Exception {
        String password = "Ab1!" + "x".repeat(68);
        given(registration.register("Ana", "ana@example.com", password)).willReturn(42L);
        mvc.perform(request("Ana", "ana@example.com", password)).andExpect(status().isCreated());
    }

    @Test
    void rejectsDatabaseNullCharacterWithFieldError() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Ana\\u0000\",\"email\":\"ana@example.com\","
                                + "\"password\":\"Contrasena1!\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fullName").isArray());
        verifyNoInteractions(registration);
    }

    private org.springframework.test.web.servlet.RequestBuilder request(String name, String email, String password) {
        return post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\""
                        + password + "\"}");
    }
}
