
package io.github.lear111.quizforge.auth.infrastructure;

import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import io.github.lear111.quizforge.auth.domain.UserRepository;
import io.github.lear111.quizforge.auth.domain.UsernameTakenException;

@Repository
public class MyBatisUserRepository implements UserRepository {

    private final UserMapper userMapper;

    public MyBatisUserRepository(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public long create(String username, String passwordHash, Instant createdAt) {
        UserRow user = new UserRow();
        user.setUsername(username);
        user.setPasswordHash(passwordHash);
        user.setCreatedAt(LocalDateTime.ofInstant(createdAt, ZoneOffset.UTC));

        int inserted;
        try {
            inserted = userMapper.insert(user);
        } catch (DuplicateKeyException exception) {
            if (exception.getMostSpecificCause() instanceof SQLException cause
                    && cause.getErrorCode() == 1062
                    && cause.getMessage() != null
                    && (cause.getMessage().endsWith("'users.uk_users_username_normalized'")
                            || cause.getMessage().endsWith("'uk_users_username_normalized'"))) {
                throw new UsernameTakenException(exception);
            }

            throw exception;
        }
        Long userId = user.getUserId();

        if (inserted != 1 || userId == null) {
            throw new IllegalStateException("Expected one inserted user with a generated ID");
        }

        return userId;
    }

    @Override
    public Optional<Credentials> findByNormalizedUsername(String username) {
        return userMapper.findByNormalizedUsername(username)
                .map(user -> new Credentials(user.getUserId(), user.getUsername(), user.getPasswordHash()));
    }
}
