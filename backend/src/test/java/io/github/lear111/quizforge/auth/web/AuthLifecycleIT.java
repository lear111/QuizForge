package io.github.lear111.quizforge.auth.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import io.github.lear111.quizforge.MySqlIntegrationTest;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1", "server.servlet.session.cookie.secure=false"
})
@Import(AuthLifecycleIT.TestTime.class)
class AuthLifecycleIT extends MySqlIntegrationTest {

    private static final String PASSWORD = " 真实浏览器😀 session fixture ";

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private TestClock clock;

    @Test
    void loginRotatesSessionAndCsrfAndLogoutIsolatedUntilAbsoluteExpiry() throws Exception {
        String username = "Life_" + UUID.randomUUID().toString().substring(0, 8);
        try (var first = client(); var second = client(); var replay = HttpClient.newHttpClient()) {
            var guest = get(first);
            assertError(guest, 401, "AUTH_REQUIRED");
            String oldCookie = sessionCookie(guest);
            String oldCsrf = token(guest);
            assertThat(post(first, "/register", oldCsrf, Map.of(
                    "username", username, "password", PASSWORD, "confirmPassword", PASSWORD)).statusCode())
                    .isEqualTo(201);
            assertError(post(first, "/login", oldCsrf,
                    Map.of("username", username, "password", PASSWORD + "x")), 401, "BAD_CREDENTIALS");
            assertError(post(first, "/login", oldCsrf,
                    Map.of("username", username + "x", "password", PASSWORD)), 401, "BAD_CREDENTIALS");

            var firstLogin = login(first, username, oldCsrf);
            String firstCookie = sessionCookie(firstLogin);
            assertThat(firstCookie.equals(oldCookie)).isFalse();
            assertThat(firstLogin.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[1])
                    .contains("Max-Age=604800");
            assertError(replayGet(replay, oldCookie), 401, "AUTH_REQUIRED");
            assertError(post(first, "/logout", oldCsrf, null), 403, "CSRF_INVALID");

            var authenticated = get(first);
            assertThat(authenticated.statusCode()).isEqualTo(200);
            var identity = json.readTree(authenticated.body());
            assertThat(identity.get("username").stringValue()).isEqualTo(username);
            Instant expiresAt = Instant.parse(identity.get("expiresAt").stringValue());
            assertThat(expiresAt).isEqualTo(clock.instant().plus(Duration.ofDays(7)));
            assertError(post(first, "/login", token(authenticated),
                    Map.of("username", username, "password", PASSWORD)), 409, "ALREADY_AUTHENTICATED");

            login(second, username, token(get(second)));
            var signedOut = post(first, "/logout", token(authenticated), null);
            assertThat(signedOut.statusCode()).isEqualTo(204);
            assertThat(signedOut.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[1])
                    .contains("Max-Age=0");
            assertError(replayGet(replay, firstCookie), 401, "AUTH_REQUIRED");

            clock.set(expiresAt.minusMillis(1));
            var beforeExpiry = get(second);
            assertThat(beforeExpiry.statusCode()).isEqualTo(200);
            assertThat(json.readTree(beforeExpiry.body()).get("expiresAt").stringValue())
                    .isEqualTo(expiresAt.toString());
            clock.set(expiresAt);
            assertError(get(second), 401, "SESSION_EXPIRED");
        } finally {
            clock.set(TestClock.START);
        }
    }

    private HttpResponse<String> login(HttpClient client, String username, String csrf) throws Exception {
        var response = post(client, "/login", csrf,
                Map.of("username", username.toLowerCase(Locale.ROOT), "password", PASSWORD));
        assertThat(response.statusCode()).isEqualTo(200);
        return response;
    }

    private HttpResponse<String> get(HttpClient client) throws Exception {
        return client.send(HttpRequest.newBuilder(uri("/session")).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> replayGet(HttpClient client, String cookie) throws Exception {
        return client.send(HttpRequest.newBuilder(uri("/session")).header("Cookie", cookie).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(HttpClient client, String path, String csrf, Map<String, String> body)
            throws Exception {
        var request = HttpRequest.newBuilder(uri(path)).header("X-CSRF-Token", csrf).timeout(Duration.ofSeconds(15));
        if (body == null) {
            request.POST(HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + "/api/v1/auth" + path);
    }

    private void assertError(HttpResponse<String> response, int status, String code) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(json.readTree(response.body()).get("code").stringValue()).isEqualTo(code);
    }

    private static HttpClient client() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    }

    private static String token(HttpResponse<?> response) {
        return response.headers().firstValue("X-CSRF-Token").orElseThrow();
    }

    private static String sessionCookie(HttpResponse<?> response) {
        return response.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TestTime {

        @Bean
        @Primary
        TestClock testClock() {
            return new TestClock();
        }
    }

    static final class TestClock extends Clock {
        private static final Instant START = Instant.parse("2026-01-01T12:00:00Z");
        private final AtomicReference<Instant> time = new AtomicReference<>(START);

        void set(Instant value) {
            time.set(value);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(instant(), zone);
        }

        @Override
        public Instant instant() {
            return time.get();
        }
    }
}
