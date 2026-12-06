package io.github.lear111.quizforge;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

public abstract class MySqlIntegrationTest {

    private static final class Database {
        private static final MySQLContainer MYSQL = start();

        private static MySQLContainer start() {
            var mysql = new MySQLContainer(DockerImageName.parse(
                    "mysql:8.4.11@sha256:0f51e63e537a1f176423fa03ef559aabe6fa4372a53160a44bc7e75da7d15364")
                    .asCompatibleSubstituteFor("mysql"));
            mysql.start();
            return mysql;
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", Database.MYSQL::getJdbcUrl);
        properties.add("spring.datasource.username", Database.MYSQL::getUsername);
        properties.add("spring.datasource.password", Database.MYSQL::getPassword);
    }
}
