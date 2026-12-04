package io.github.lear111.quizforge.auth.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AuthRateLimiterTest {

    @Test
    void independentRegistrationAndLoginQuotasRecoverAfterTheWindow() throws InterruptedException {
        var limiter = new AuthRateLimiter(1, 2, 2, 2, 3, 2);
        assertThat(limiter.checkRegistration("source-a")).isEmpty();
        assertThat(limiter.checkRegistration("source-a")).hasValueSatisfying(limit -> {
            assertThat(limit.type()).isEqualTo(RateLimit.Type.REGISTRATION_SOURCE);
            assertThat(limit.retryAfterSeconds()).isPositive();
        });
        assertThat(limiter.checkRegistration("source-b")).isEmpty();

        assertThat(limiter.checkLogin("source-a", "alice")).isEmpty();
        assertThat(limiter.checkLogin("source-b", "alice")).isEmpty();
        assertThat(limiter.checkLogin("source-c", "alice").map(RateLimit::type))
                .contains(RateLimit.Type.LOGIN_USERNAME);
        assertThat(limiter.checkLogin("source-a", "bob")).isEmpty();
        assertThat(limiter.checkLogin("source-a", "carol")).isEmpty();
        assertThat(limiter.checkLogin("source-a", "dave").map(RateLimit::type))
                .contains(RateLimit.Type.LOGIN_SOURCE);
        assertThat(limiter.checkLogin("source-a", "alice").map(RateLimit::type))
                .contains(RateLimit.Type.LOGIN_SOURCE_AND_USERNAME);

        Thread.sleep(2100);
        assertThat(limiter.checkRegistration("source-a")).isEmpty();
        assertThat(limiter.checkLogin("source-a", "alice")).isEmpty();
    }
}
