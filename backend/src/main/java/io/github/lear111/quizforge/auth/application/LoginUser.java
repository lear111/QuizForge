package io.github.lear111.quizforge.auth.application;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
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
    private final String placeholderPasswordHash;

    LoginUser(UserRepository users, PasswordEncoder passwordEncoder, AuthRateLimiter rateLimiter) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.rateLimiter = rateLimiter;
        // 启动时提前生成占位哈希，查询不到账号时也执行一次密码校验。
        placeholderPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public Result execute(String source, String username, String password) {
        RegistrationValidator.Result validation = RegistrationValidator.validateCredentials(username, password);
        if (!validation.isValid()) {
            return new InvalidFields(validation.errors());
        }

        // 查询账号和统计尝试次数使用同一个小写用户名。
        String normalizedUsername = validation.username().toLowerCase(Locale.ROOT);
        Optional<RateLimit> limit = rateLimiter.checkLogin(source, normalizedUsername);
        if (limit.isPresent()) {
            return limit.get();
        }

        UserRepository.Credentials user = users.findByNormalizedUsername(normalizedUsername).orElse(null);
        String passwordHash = user == null ? placeholderPasswordHash : user.passwordHash();
        boolean passwordMatches = passwordEncoder.matches(password, passwordHash);
        // 账号不存在和密码错误共用一个结果，客户端收到同样的提示。
        if (user == null || !passwordMatches) {
            return new BadCredentials();
        }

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
