package com.maia.shared.security;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.maia.shared.security.session.TokenResponse;
import com.maia.shared.security.session.SessionService;
import com.maia.shared.security.session.RefreshTokenRequest;
import com.maia.shared.security.exception.InvalidRefreshTokenException;
import com.maia.shared.security.exception.LoginThrottledException;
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

/** Inicio, renovacion y cierre de sesion. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SessionService sessions;
    private final LoginThrottle throttle;

    public AuthController(AuthenticationManager authenticationManager, SessionService sessions,
                          LoginThrottle throttle) {
        this.authenticationManager = authenticationManager;
        this.sessions = sessions;
        this.throttle = throttle;
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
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
        return sessions.open((MaiaUserPrincipal) authentication.getPrincipal());
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return sessions.refresh(request.refreshToken());
    }

    /** Cierra esta sesion: dejan de servir su refresh token y sus tokens de acceso. */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshTokenRequest request) {
        sessions.close(request.refreshToken());
    }

    /** Cierra todas las sesiones del usuario autenticado, en todos sus dispositivos. */
    @PostMapping("/logout-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logoutAll(@AuthenticationPrincipal Jwt jwt) {
        sessions.closeAll(Long.parseLong(jwt.getSubject()));
    }

    @ExceptionHandler(InvalidRefreshTokenException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    ProblemDetail onInvalidRefreshToken(InvalidRefreshTokenException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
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
}
