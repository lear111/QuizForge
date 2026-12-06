package io.github.lear111.quizforge.auth.application;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class AuthRateLimiter {

    private final Quota registration;
    private final Quota loginByUsername;
    private final Quota loginBySource;

    AuthRateLimiter(
            @Value("${quizforge.auth.registration-rate-limit.max-attempts:5}") int registrationAttempts,
            @Value("${quizforge.auth.registration-rate-limit.window-seconds:600}") int registrationSeconds,
            @Value("${quizforge.auth.login-rate-limit.username-attempts:10}") int usernameAttempts,
            @Value("${quizforge.auth.login-rate-limit.username-window-seconds:600}") int usernameSeconds,
            @Value("${quizforge.auth.login-rate-limit.source-attempts:30}") int sourceAttempts,
            @Value("${quizforge.auth.login-rate-limit.source-window-seconds:60}") int sourceSeconds
    ) {
        registration = new Quota(registrationAttempts, registrationSeconds);
        loginByUsername = new Quota(usernameAttempts, usernameSeconds);
        loginBySource = new Quota(sourceAttempts, sourceSeconds);
    }

    synchronized Optional<RateLimit> checkRegistration(String source) {
        long now = System.nanoTime();
        long wait = registration.retryAfterNanos(source, now);
        if (wait > 0) {
            return Optional.of(new RateLimit(secondsRoundedUp(wait), RateLimit.Type.REGISTRATION_SOURCE));
        }
        registration.record(source, now);
        return Optional.empty();
    }

    synchronized Optional<RateLimit> checkLogin(String source, String username) {
        long now = System.nanoTime();
        long sourceWait = loginBySource.retryAfterNanos(source, now);
        long usernameWait = loginByUsername.retryAfterNanos(username, now);
        // 两个配额都允许时才记下一次尝试。检查和计数在同一个 synchronized 方法内完成。
        if (sourceWait == 0 && usernameWait == 0) {
            loginBySource.record(source, now);
            loginByUsername.record(username, now);
            return Optional.empty();
        }
        RateLimit.Type type;
        if (sourceWait == 0) {
            type = RateLimit.Type.LOGIN_USERNAME;
        } else if (usernameWait == 0) {
            type = RateLimit.Type.LOGIN_SOURCE;
        } else {
            type = RateLimit.Type.LOGIN_SOURCE_AND_USERNAME;
        }
        // 按较长的等待时间返回 Retry-After，保证两个配额都有时间恢复。
        return Optional.of(new RateLimit(secondsRoundedUp(Math.max(sourceWait, usernameWait)), type));
    }

    private static long secondsRoundedUp(long nanos) {
        return Math.ceilDiv(nanos, TimeUnit.SECONDS.toNanos(1));
    }

    private static final class Quota {
        private final Map<String, Window> windows = new HashMap<>();
        private final int maxAttempts;
        private final long windowNanos;
        private long cleanupAt = System.nanoTime();

        private Quota(int maxAttempts, int windowSeconds) {
            if (maxAttempts < 1 || windowSeconds < 1) {
                throw new IllegalArgumentException("Authentication rate limits must be positive");
            }
            this.maxAttempts = maxAttempts;
            windowNanos = TimeUnit.SECONDS.toNanos(windowSeconds);
        }

        private long retryAfterNanos(String key, long now) {
            if (now - cleanupAt >= 0) {
                windows.values().removeIf(window -> window.expiredAt(now));
                cleanupAt = now + windowNanos;
            }
            Window window = windows.get(key);
            if (window != null && !window.expiredAt(now) && window.attempts() >= maxAttempts) {
                return window.expiresAt() - now;
            }
            return 0;
        }

        private void record(String key, long now) {
            Window window = windows.get(key);
            // 第一笔尝试开启一个固定窗口。此后的尝试只增加次数，到期时刻保持原值。
            if (window == null || window.expiredAt(now)) {
                windows.put(key, new Window(now + windowNanos, 1));
            } else {
                windows.put(key, new Window(window.expiresAt(), window.attempts() + 1));
            }
        }
    }

    private record Window(long expiresAt, int attempts) {

        boolean expiredAt(long now) {
            return now - expiresAt >= 0;
        }
    }
}
