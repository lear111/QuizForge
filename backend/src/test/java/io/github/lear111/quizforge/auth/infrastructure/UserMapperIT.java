package io.github.lear111.quizforge.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;
import java.time.Instant;

import io.github.lear111.quizforge.auth.domain.UserRepository;
import io.github.lear111.quizforge.MySqlIntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class UserMapperIT extends MySqlIntegrationTest {

    @Autowired
    private UserMapper userMapper;

    @Test
    void insertFillsGeneratedUserId() {
        String username = "Mapper_" + UUID.randomUUID().toString().substring(0, 8);
        UserRow user = new UserRow();
        user.setUsername(username);
        user.setPasswordHash("test-only-placeholder");
        user.setCreatedAt(LocalDateTime.now(Clock.systemUTC()));

        assertThat(user.getUserId()).isNull();

        int inserted = userMapper.insert(user);

        assertThat(inserted).isEqualTo(1);
        assertThat(user.getUserId()).isNotNull().isPositive();

        UserRow saved = userMapper.selectById(user.getUserId());
        assertThat(saved).isNotNull();
        assertThat(saved.getUsername()).isEqualTo(username);
        assertThat(saved.getUsernameNormalized()).isEqualTo(username.toLowerCase(Locale.ROOT));
    }

    @Autowired
    private UserRepository userRepository;

    @Test
    void createReturnsGeneratedUserId() {
        String username = "Repo_" + UUID.randomUUID().toString().substring(0, 8);
        Instant createdAt = Instant.parse("2026-01-01T12:34:56.123456Z");

        long userId = userRepository.create(username, "test-only-placeholder", createdAt);

        assertThat(userId).isPositive();

        UserRow saved = userMapper.selectById(userId);
        assertThat(saved).isNotNull();
        assertThat(saved.getUsername()).isEqualTo(username);
        assertThat(saved.getCreatedAt())
                .isEqualTo(LocalDateTime.parse("2026-01-01T12:34:56.123456"));
    }
}
