package com.maia.shared.security;

import com.maia.shared.security.LoginThrottle.LoginThrottledException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Inicio de sesion: cambia correo y clave por un token de acceso. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenService tokenService;
    private final LoginThrottle throttle;

    public AuthController(AuthenticationManager authenticationManager, JwtTokenService tokenService,
                          LoginThrottle throttle) {
        this.authenticationManager = authenticationManager;
        this.tokenService = tokenService;
        this.throttle = throttle;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        // IP de la conexion. Detras de un proxy, habilitar server.forward-headers-strategy para usar la del cliente
        String clientIp = httpRequest.getRemoteAddr();
        throttle.checkAllowed(request.email(), clientIp);
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));
        } catch (AuthenticationException ex) {
            throttle.recordFailure(request.email(), clientIp);
            throw ex;
        }
        throttle.recordSuccess(request.email(), clientIp);
        JwtTokenService.IssuedToken token = tokenService.issue((MaiaUserPrincipal) authentication.getPrincipal());
        return new LoginResponse(token.value(), "Bearer", token.expiresInSeconds());
    }

    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    ProblemDetail onAuthenticationFailure(AuthenticationException ex) {
        // Mensaje generico: no revela si el correo existe o si la cuenta esta inactiva
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Credenciales invalidas");
    }

    @ExceptionHandler(LoginThrottledException.class)
    ResponseEntity<ProblemDetail> onThrottled(LoginThrottledException ex) {
        long seconds = Math.max(1, (ex.retryAfter().toMillis() + 999) / 1000);
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                "Demasiados intentos fallidos. Intenta de nuevo en " + seconds + " segundos.");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(seconds))
                .body(body);
    }

    public record LoginRequest(
            @NotBlank @Email @Size(max = 150) String email,
            @NotBlank @Size(max = 128) String password) {
    }

    public record LoginResponse(String accessToken, String tokenType, long expiresIn) {
    }
}
