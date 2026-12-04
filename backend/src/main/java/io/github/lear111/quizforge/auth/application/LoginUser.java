package io.github.lear111.quizforge.auth.application;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import io.github.lear111.quizforge.auth.domain.RegistrationValidator;
import io.github.lear111.quizforge.auth.domain.UserRepository;

@Service
public class LoginUser {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthRateLimiter rateLimiter;
    private final String placeholderHash;

    LoginUser(UserRepository users, PasswordEncoder passwordEncoder, AuthRateLimiter rateLimiter) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.rateLimiter = rateLimiter;
        placeholderHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public Result execute(String source, String username, String password) {
        var validation = RegistrationValidator.validateCredentials(username, password);
        if (!validation.isValid()) {
            return new InvalidFields(validation.errors());
        }

        String normalizedUsername = validation.username().toLowerCase(Locale.ROOT);
        var limit = rateLimiter.checkLogin(source, normalizedUsername);
        if (limit.isPresent()) {
            return limit.get();
        }

        var credentials = users.findByNormalizedUsername(normalizedUsername);
        String storedHash = credentials.map(UserRepository.Credentials::passwordHash).orElse(placeholderHash);
        if (!passwordEncoder.matches(password, storedHash) || credentials.isEmpty()) {
            return new BadCredentials();
        }
        var user = credentials.get();
        return new Authenticated(user.userId(), user.username());
    }

    public sealed interface Result permits Authenticated, BadCredentials, InvalidFields, RateLimit {
    }

    public record Authenticated(long userId, String username) implements Result {
    }

    public record BadCredentials() implements Result {
    }

    public record InvalidFields(Map<String, String> fields) implements Result {
    }
}
