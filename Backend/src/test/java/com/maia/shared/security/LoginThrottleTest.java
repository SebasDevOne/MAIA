package com.maia.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.maia.agent.support.MutableClock;
import com.maia.shared.security.exception.LoginThrottledException;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class LoginThrottleTest {

    private static final String IP = "10.0.0.7";

    private final MutableClock clock = new MutableClock();
    private final LoginThrottle throttle =
            new LoginThrottle(new LoginThrottleProperties(3, 5, Duration.ofMinutes(15), 100), clock);

    @Test
    void blocksTheAccountAfterTooManyFailuresUntilTheWindowExpires() {
        failTimes("ana@maia.local", IP, 3);

        assertThatThrownBy(() -> throttle.checkAllowed("ANA@maia.local ", IP))
                .isInstanceOfSatisfying(LoginThrottledException.class,
                        ex -> assertThat(ex.retryAfter()).isEqualTo(Duration.ofMinutes(15)));

        clock.advance(Duration.ofMinutes(10));
        assertThatThrownBy(() -> throttle.checkAllowed("ana@maia.local", IP))
                .isInstanceOfSatisfying(LoginThrottledException.class,
                        ex -> assertThat(ex.retryAfter()).isEqualTo(Duration.ofMinutes(5)));

        clock.advance(Duration.ofMinutes(5));
        assertThatCode(() -> throttle.checkAllowed("ana@maia.local", IP)).doesNotThrowAnyException();
    }

    @Test
    void sameAccountFromAnotherIpIsNotBlocked() {
        failTimes("ana@maia.local", IP, 3);

        assertThatCode(() -> throttle.checkAllowed("ana@maia.local", "10.0.0.8")).doesNotThrowAnyException();
    }

    @Test
    void sprayingManyEmailsFromOneIpBlocksThatIp() {
        for (int i = 0; i < 5; i++) {
            throttle.recordFailure("user" + i + "@maia.local", IP);
        }

        assertThatThrownBy(() -> throttle.checkAllowed("otro@maia.local", IP))
                .isInstanceOf(LoginThrottledException.class);
    }

    @Test
    void successfulLoginClearsTheAccountCounter() {
        failTimes("ana@maia.local", IP, 2);
        throttle.recordSuccess("ana@maia.local", IP);
        failTimes("ana@maia.local", IP, 2);

        assertThatCode(() -> throttle.checkAllowed("ana@maia.local", IP)).doesNotThrowAnyException();
    }

    @Test
    void fillingTheRegistryDoesNotUnblockAnAccount() {
        failTimes("ana@maia.local", IP, 3);

        for (int i = 0; i < 300; i++) {
            throttle.recordFailure("relleno" + i + "@maia.local", "10.1." + (i / 200) + "." + (i % 200));
        }

        assertThatThrownBy(() -> throttle.checkAllowed("ana@maia.local", IP))
                .isInstanceOf(LoginThrottledException.class);
    }

    private void failTimes(String email, String ip, int times) {
        for (int i = 0; i < times; i++) {
            throttle.recordFailure(email, ip);
        }
    }
}
