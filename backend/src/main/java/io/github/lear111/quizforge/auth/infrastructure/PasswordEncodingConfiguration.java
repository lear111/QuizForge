package io.github.lear111.quizforge.auth.infrastructure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration(proxyBeanMethods = false)
public class PasswordEncodingConfiguration {

    @Bean
    PasswordEncoder passwordEncoder() {
        // 参数依次为盐长度、哈希长度、并行度、内存 KiB、迭代次数。
        return new Argon2PasswordEncoder(16, 32, 1, 19 * 1024, 2);
    }
}