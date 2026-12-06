package io.github.lear111.quizforge.auth.application;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import io.github.lear111.quizforge.auth.domain.RegistrationValidator;
import io.github.lear111.quizforge.auth.domain.UserRepository;
import io.github.lear111.quizforge.auth.domain.UsernameTakenException;

@Service
public class RegisterUser {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate transactions;
    private final AuthRateLimiter rateLimiter;

    public RegisterUser(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            TransactionTemplate transactions,
            AuthRateLimiter rateLimiter
    ) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.transactions = transactions;
        this.rateLimiter = rateLimiter;
    }

    public Result execute(String source, String username, String password, String confirmPassword) {
        RegistrationValidator.Result validation =
                RegistrationValidator.validate(username, password, confirmPassword);

        if (!validation.isValid()) {
            return new InvalidFields(validation.errors());
        }

        // 检查剩余次数后再计算密码哈希，避免为已经限流的请求做昂贵计算。
        Optional<RateLimit> limit = rateLimiter.checkRegistration(source);
        if (limit.isPresent()) {
            return limit.get();
        }

        String acceptedUsername = validation.username();
        String passwordHash = passwordEncoder.encode(password);
        Instant createdAt = Instant.now();
        try {
            transactions.executeWithoutResult(status ->
                    users.create(acceptedUsername, passwordHash, createdAt));
        } catch (UsernameTakenException exception) {
            // 并发请求可能同时使用一个用户名，数据库的唯一约束只允许一条记录写入。
            throw new UsernameTaken(exception);
        }

        return new Registered(acceptedUsername);
    }

    public sealed interface Result permits Registered, InvalidFields, RateLimit {
    }

    public record Registered(String username) implements Result {
    }

    public record InvalidFields(Map<String, String> fields) implements Result {
    }

    public static final class UsernameTaken extends RuntimeException {

        private UsernameTaken(UsernameTakenException cause) {
            super("Username is already in use", cause);
        }
    }
}
