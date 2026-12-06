package io.github.lear111.quizforge.auth.web;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.stereotype.Component;

import io.github.lear111.quizforge.auth.application.LoginUser;

@Component
class AuthSessions {

    static final String IDENTITY_ATTRIBUTE = "quizforge.auth.identity.v1";
    static final Duration AUTHENTICATED_LIFETIME = Duration.ofDays(7);
    private static final String EXPIRED_ATTRIBUTE = "quizforge.auth.sessionExpired";

    private final Clock clock;
    private final CsrfTokenRepository csrfTokens;

    AuthSessions(Clock clock, CsrfTokenRepository csrfTokens) {
        this.clock = clock;
        this.csrfTokens = csrfTokens;
    }

    SessionIdentity read(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute(IDENTITY_ATTRIBUTE) instanceof String encoded)) {
            return null;
        }

        SessionIdentity identity = SessionIdentity.decode(encoded);
        if (identity == null) {
            session.invalidate();
            return null;
        }
        // 认证有效期从登录时刻算起。即使访问刷新了框架的空闲计时，原到期时刻也保持原值。
        if (!now().isBefore(identity.expiresAt())) {
            session.invalidate();
            request.setAttribute(EXPIRED_ATTRIBUTE, true);
            return null;
        }
        return identity;
    }

    SessionView start(HttpServletRequest request, HttpServletResponse response, LoginUser.Authenticated user) {
        Instant authenticatedAt = now();
        SessionIdentity identity = new SessionIdentity(user.userId(), user.username(), authenticatedAt);
        HttpSession session = request.getSession(true);
        // 登录成功后更换访客会话 ID，并清除访客的 CSRF 令牌。
        request.changeSessionId();
        csrfTokens.saveToken(null, request, response);
        // 用固定的 v1 格式保存身份，保证程序更新后仍能读出已有会话。
        session.setAttribute(IDENTITY_ATTRIBUTE, identity.encode());
        session.setAttribute(FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME,
                Long.toString(user.userId()));
        session.setMaxInactiveInterval(Math.toIntExact(AUTHENTICATED_LIFETIME.toSeconds()));
        return identity.view(authenticatedAt);
    }

    void end(HttpServletRequest request) {
        // 只删除当前请求携带的会话。其他浏览器或设备的独立会话仍然有效。
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    static String unauthenticatedCode(HttpServletRequest request) {
        return Boolean.TRUE.equals(request.getAttribute(EXPIRED_ATTRIBUTE)) ? "SESSION_EXPIRED" : "AUTH_REQUIRED";
    }

    record SessionIdentity(long userId, String username, Instant authenticatedAt) {

        Instant expiresAt() {
            return authenticatedAt.plus(AUTHENTICATED_LIFETIME);
        }

        SessionView view(Instant now) {
            return new SessionView(username, expiresAt().toString(), now.toString());
        }

        String encode() {
            // 按顺序保存用户 ID、用户名和登录时间的毫秒值，和下方 decode 对应。
            return userId + ":" + username + ":" + authenticatedAt.toEpochMilli();
        }

        static SessionIdentity decode(String encoded) {
            String[] fields = encoded.split(":", -1);
            if (fields.length != 3 || !fields[1].matches("[A-Za-z0-9_]{3,32}")) {
                return null;
            }
            try {
                long userId = Long.parseLong(fields[0]);
                return userId > 0
                        ? new SessionIdentity(userId, fields[1], Instant.ofEpochMilli(Long.parseLong(fields[2])))
                        : null;
            } catch (NumberFormatException exception) {
                return null;
            }
        }
    }

    record SessionView(String username, String expiresAt, String serverTime) {
    }
}
