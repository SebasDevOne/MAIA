package com.maia.shared.security;

import java.util.Map;
import java.util.Comparator;
import com.maia.shared.security.exception.LoginThrottledException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Freno contra fuerza bruta en el login, con ventana fija y en memoria.
 * <p>
 * Solo cuentan los intentos fallidos; un login correcto limpia el contador de esa cuenta. Al superar el limite,
 * el login responde 429 sin siquiera validar la clave, hasta que vence la ventana.
 * <p>
 * Limitacion conocida: el estado vive en cada instancia. Con varias instancias detras de un balanceador,
 * el limite efectivo se multiplica; en ese caso conviene moverlo a Redis o al API gateway.
 */
@Component
public class LoginThrottle {

    private static final Logger log = LoggerFactory.getLogger(LoginThrottle.class);

    private final LoginThrottleProperties properties;
    private final Clock clock;
    private final ConcurrentMap<String, Window> windows = new ConcurrentHashMap<>();

    public LoginThrottle(LoginThrottleProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    /** Lanza {@link LoginThrottledException} si la cuenta o la IP superaron el limite. */
    public void checkAllowed(String email, String clientIp) {
        Instant now = clock.instant();
        Optional<Duration> wait = blockedFor(accountKey(email, clientIp), properties.maxFailuresPerAccount(), now)
                .or(() -> blockedFor(ipKey(clientIp), properties.maxFailuresPerIp(), now));
        if (wait.isPresent()) {
            throw new LoginThrottledException(wait.get());
        }
    }

    public void recordFailure(String email, String clientIp) {
        Instant now = clock.instant();
        evictIfTooMany(now);
        increment(accountKey(email, clientIp), now);
        increment(ipKey(clientIp), now);
    }

    public void recordSuccess(String email, String clientIp) {
        windows.remove(accountKey(email, clientIp));
    }

    private Optional<Duration> blockedFor(String key, int maxFailures, Instant now) {
        Window window = windows.get(key);
        if (window == null || window.expired(now, properties.window()) || window.failures() < maxFailures) {
            return Optional.empty();
        }
        return Optional.of(Duration.between(now, window.start().plus(properties.window())));
    }

    private void increment(String key, Instant now) {
        windows.compute(key, (k, current) -> current == null || current.expired(now, properties.window())
                ? new Window(now, 1)
                : new Window(current.start(), current.failures() + 1));
    }

    /** Evita que un atacante llene la memoria con correos o IP distintos. */
    private void evictIfTooMany(Instant now) {
        if (windows.size() < properties.maxTrackedKeys()) {
            return;
        }
        windows.entrySet().removeIf(e -> e.getValue().expired(now, properties.window()));
        if (windows.size() >= properties.maxTrackedKeys()) {
            // Se olvida la decima parte con menos fallos: borrar todo permitiria desbloquearse llenando el registro
            log.warn("Freno de login lleno ({} claves vigentes); se descartan las menos activas", windows.size());
            windows.entrySet().stream()
                    .map(e -> Map.entry(e.getKey(), e.getValue()))
                    .sorted(Comparator.comparingInt((Map.Entry<String, Window> e) -> e.getValue().failures())
                            .thenComparing(e -> e.getValue().start()))
                    .limit(Math.max(1, properties.maxTrackedKeys() / 10))
                    .forEach(e -> windows.remove(e.getKey()));
        }
    }

    private static String accountKey(String email, String clientIp) {
        String normalized = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        return "account:" + normalized + "|" + clientIp;
    }

    private static String ipKey(String clientIp) {
        return "ip:" + clientIp;
    }

    private record Window(Instant start, int failures) {

        boolean expired(Instant now, Duration length) {
            return !now.isBefore(start.plus(length));
        }
    }
}
