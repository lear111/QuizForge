package io.github.lear111.quizforge.auth.domain;

import java.time.Instant;
import java.util.Optional;

public interface UserRepository {

    /**
     * 保存通过校验的用户名和密码哈希，返回数据库生成的用户 ID。
     */
    long create(String username, String passwordHash, Instant createdAt);

    Optional<Credentials> findByNormalizedUsername(String username);

    record Credentials(long userId, String username, String passwordHash) {
        @Override
        public String toString() {
            return "Credentials[userId=" + userId + "]";
        }
    }
}
