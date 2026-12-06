package io.github.lear111.quizforge.auth.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import io.github.lear111.quizforge.MySqlIntegrationTest;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "server.servlet.session.cookie.secure=false"
})
class RegistrationIT extends MySqlIntegrationTest {

    private static final String PASSWORD = "registration-fixture-password";
    private static final String JSON = "application/json";

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private JdbcTemplate database;

    @Test
    void concurrentCaseVariantsAreProtectedAndCreateOneAccount() throws Exception {
        String username = "Conflict_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        String normalized = username.toLowerCase(Locale.ROOT);
        String firstBody = registrationJson(username);
        String secondBody = registrationJson(normalized);

        try (var firstClient = newBrowser(); var secondClient = newBrowser();
                var requests = Executors.newFixedThreadPool(2)) {
            String firstToken = createGuestSession(firstClient);
            String secondToken = createGuestSession(secondClient);
            assertError(post(firstClient, null, JSON, HttpRequest.BodyPublishers.ofString(firstBody)),
                    403, "CSRF_INVALID");
            assertError(post(firstClient, secondToken, JSON, HttpRequest.BodyPublishers.ofString(firstBody)),
                    403, "CSRF_INVALID");
            assertInvalidInputs(firstClient, firstToken);

            var ready = new CountDownLatch(2);
            var first = requests.submit(() -> concurrentPost(firstClient, firstToken, firstBody, ready));
            var second = requests.submit(() -> concurrentPost(secondClient, secondToken, secondBody, ready));
            var firstResult = first.get(30, TimeUnit.SECONDS);
            var secondResult = second.get(30, TimeUnit.SECONDS);

            assertThat(new int[] { firstResult.statusCode(), secondResult.statusCode() })
                    .containsExactlyInAnyOrder(201, 409);
            var conflict = firstResult.statusCode() == 409 ? firstResult : secondResult;
            var created = firstResult.statusCode() == 201 ? firstResult : secondResult;
            assertError(conflict, 409, "USERNAME_TAKEN");
            assertThat(json.readTree(created.body()).get("username").stringValue()).isIn(username, normalized);
            assertThat(database.queryForObject(
                    "SELECT COUNT(*) FROM users WHERE username_normalized = ?", Integer.class, normalized))
                    .isEqualTo(1);
            assertThat(database.queryForObject(
                    "SELECT password_hash FROM users WHERE username_normalized = ?", String.class, normalized))
                    .startsWith("$argon2id$");
            assertRateLimit(firstClient, firstToken, firstBody);
        } finally {
            database.update("DELETE FROM users WHERE username_normalized = ?", normalized);
        }
    }

    private String createGuestSession(HttpClient client) throws IOException, InterruptedException {
        var response = client.send(HttpRequest.newBuilder(api("/session")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertError(response, 401, "AUTH_REQUIRED");
        assertThat(response.headers().firstValue("WWW-Authenticate"))
                .contains("Session realm=\"QuizForge\"");
        String cookie = response.headers().firstValue("Set-Cookie").orElseThrow();
        assertThat(cookie.startsWith("QF_SESSION=")).isTrue();
        assertThat(cookie.substring(cookie.indexOf(';'))).contains("Path=/api/v1", "HttpOnly", "SameSite=Lax");
        assertThat(json.readTree(response.body()).has("username")).isFalse();
        return response.headers().firstValue("X-CSRF-Token").orElseThrow();
    }

    private void assertInvalidInputs(HttpClient client, String token) throws IOException, InterruptedException {
        var invalid = post(client, token, JSON,
                HttpRequest.BodyPublishers.ofString("{\"username\":\"a\",\"password\":null}"));
        assertError(invalid, 400, "VALIDATION_FAILED");
        assertThat(json.readTree(invalid.body()).at("/fields/username").stringValue()).isEqualTo("LENGTH");
        assertThat(json.readTree(invalid.body()).at("/fields/password").stringValue()).isEqualTo("REQUIRED");
        var unknownField = post(client, token, JSON, HttpRequest.BodyPublishers.ofString("{\"email\":\"extra\"}"));
        assertError(unknownField, 400, "VALIDATION_FAILED");
        assertThat(json.readTree(unknownField.body()).has("fields")).isFalse();
        var duplicateKey = post(client, token, JSON,
                HttpRequest.BodyPublishers.ofString("{\"username\":\"alice\",\"username\":\"bob\"}"));
        assertError(duplicateKey, 400, "VALIDATION_FAILED");
        assertThat(json.readTree(duplicateKey.body()).has("fields")).isFalse();
        assertError(post(client, token, JSON, HttpRequest.BodyPublishers.ofString("{\"username\":123}")),
                400, "VALIDATION_FAILED");
        assertError(post(client, token, JSON, HttpRequest.BodyPublishers.ofString("{} {}")),
                400, "VALIDATION_FAILED");
        assertError(post(client, token, "text/plain", HttpRequest.BodyPublishers.ofString("{}")),
                415, "UNSUPPORTED_MEDIA_TYPE");
        assertError(post(client, token, JSON, HttpRequest.BodyPublishers.ofString(" ".repeat(8193))),
                413, "REQUEST_TOO_LARGE");
        assertError(post(client, token, JSON,
                HttpRequest.BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(new byte[8193]))),
                413, "REQUEST_TOO_LARGE");
    }

    private void assertRateLimit(HttpClient client, String token, String body)
            throws IOException, InterruptedException {
        for (int i = 0; i < 3; i++) {
            assertError(post(client, token, JSON, HttpRequest.BodyPublishers.ofString(body)),
                    409, "USERNAME_TAKEN");
        }
        var limited = post(client, token, JSON, HttpRequest.BodyPublishers.ofString(body));
        assertError(limited, 429, "RATE_LIMITED");
        assertThat(limited.headers().firstValueAsLong("Retry-After").orElseThrow()).isBetween(1L, 600L);
    }

    private HttpResponse<String> concurrentPost(HttpClient client, String token, String body, CountDownLatch ready)
            throws IOException, InterruptedException {
        ready.countDown();
        if (!ready.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("The concurrent registration request did not start");
        }
        return post(client, token, JSON, HttpRequest.BodyPublishers.ofString(body));
    }

    private HttpResponse<String> post(HttpClient client, String token, String contentType,
            HttpRequest.BodyPublisher body) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(api("/register"))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", contentType)
                .POST(body);
        if (token != null) {
            request.header("X-CSRF-Token", token);
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpClient newBrowser() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .cookieHandler(new CookieManager())
                .version(HttpClient.Version.HTTP_1_1)
                .build();
    }

    private URI api(String path) {
        return URI.create("http://127.0.0.1:" + port + "/api/v1/auth" + path);
    }

    private String registrationJson(String username) {
        return json.writeValueAsString(Map.of(
                "username", username,
                "password", PASSWORD,
                "confirmPassword", PASSWORD
        ));
    }

    private void assertError(HttpResponse<String> response, int status, String code) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Cache-Control")).contains("no-store");
        var error = json.readTree(response.body());
        assertThat(error.get("code").stringValue()).isEqualTo(code);
        assertThat(Instant.parse(error.get("serverTime").stringValue())).isNotNull();
    }
}
