package io.github.lear111.quizforge.auth.web;

import java.io.IOException;
import java.util.Map;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.lear111.quizforge.auth.application.LoginUser;
import io.github.lear111.quizforge.auth.application.RateLimit;
import io.github.lear111.quizforge.auth.application.RegisterUser;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;

@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    // 这里检查 HTTP 请求体的大小和格式。用户名和密码的业务规则由注册、登录服务判断。
    private static final int MAX_REQUEST_BYTES = 8 * 1024;
    private static final Set<String> REGISTRATION_FIELDS = Set.of("username", "password", "confirmPassword");
    private static final Set<String> LOGIN_FIELDS = Set.of("username", "password");

    private final RegisterUser registerUser;
    private final LoginUser loginUser;
    private final AuthSessions sessions;
    private final RequestSource requestSource;
    private final ObjectReader jsonReader;

    AuthController(RegisterUser registerUser, LoginUser loginUser, AuthSessions sessions,
            RequestSource requestSource, ObjectMapper json) {
        this.registerUser = registerUser;
        this.loginUser = loginUser;
        this.sessions = sessions;
        this.requestSource = requestSource;
        this.jsonReader = json.reader().with(
                DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
                DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY
        );
    }

    @GetMapping(value = "/session", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<?> session(HttpServletRequest request) {
        // 前端和 Postman 都从这个接口取得 CSRF 令牌。访客收到 401 时也会拿到令牌。
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthSessions.SessionIdentity identity) {
            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .header(token.getHeaderName(), token.getToken())
                    .body(identity.view(sessions.now()));
        }
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.WWW_AUTHENTICATE, AuthWebSecurity.SESSION_CHALLENGE)
                .header(token.getHeaderName(), token.getToken())
                .body(new AuthError(AuthSessions.unauthenticatedCode(request), sessions.now()));
    }

    @PostMapping(value = "/register", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<?> register(HttpServletRequest request) throws IOException {
        if (isAuthenticated()) {
            return error(HttpStatus.CONFLICT, "ALREADY_AUTHENTICATED");
        }
        JsonNode body = readJsonBody(request, REGISTRATION_FIELDS);
        String username = body.path("username").stringValue(null);
        String password = body.path("password").stringValue(null);
        String confirmPassword = body.path("confirmPassword").stringValue(null);

        RegisterUser.Result result = registerUser.execute(requestSource.address(request),
                username, password, confirmPassword);
        return switch (result) {
            case RegisterUser.Registered created -> ResponseEntity.status(HttpStatus.CREATED)
                    .cacheControl(CacheControl.noStore()).body(created);
            case RegisterUser.InvalidFields invalid -> invalidFields(invalid.fields());
            case RateLimit limit -> rateLimited(request, limit);
        };
    }

    @PostMapping(value = "/login", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<?> login(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (isAuthenticated()) {
            return error(HttpStatus.CONFLICT, "ALREADY_AUTHENTICATED");
        }
        JsonNode body = readJsonBody(request, LOGIN_FIELDS);
        String username = body.path("username").stringValue(null);
        String password = body.path("password").stringValue(null);

        // 先核对账号和密码，通过后才建立已登录的会话。
        LoginUser.Result result = loginUser.execute(requestSource.address(request), username, password);
        return switch (result) {
            case LoginUser.Authenticated authenticated -> ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .body(sessions.start(request, response, authenticated));
            case LoginUser.BadCredentials ignored -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .cacheControl(CacheControl.noStore())
                    .header(HttpHeaders.WWW_AUTHENTICATE, AuthWebSecurity.SESSION_CHALLENGE)
                    .body(new AuthError("BAD_CREDENTIALS"));
            case LoginUser.InvalidFields invalid -> invalidFields(invalid.fields());
            case RateLimit limit -> rateLimited(request, limit);
        };
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(HttpServletRequest request) {
        sessions.end(request);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    private JsonNode readJsonBody(HttpServletRequest request, Set<String> allowedFields) throws IOException {
        if (!acceptsJson(request.getContentType())) {
            throw new InvalidJsonRequest(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE");
        }
        if (request.getContentLengthLong() > MAX_REQUEST_BYTES) {
            throw new InvalidJsonRequest(HttpStatus.CONTENT_TOO_LARGE, "REQUEST_TOO_LARGE");
        }

        // 请求可能没有声明长度。最多多读 1 个字节，用来判断实际请求体是否超限。
        byte[] bytes = request.getInputStream().readNBytes(MAX_REQUEST_BYTES + 1);
        if (bytes.length > MAX_REQUEST_BYTES) {
            throw new InvalidJsonRequest(HttpStatus.CONTENT_TOO_LARGE, "REQUEST_TOO_LARGE");
        }

        JsonNode body;
        try {
            body = jsonReader.readTree(bytes);
        } catch (JacksonException exception) {
            throw new InvalidJsonRequest(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED");
        }

        if (body == null || !body.isObject()) {
            throw new InvalidJsonRequest(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED");
        }
        for (String field : body.propertyNames()) {
            JsonNode value = body.get(field);
            if (!allowedFields.contains(field) || (!value.isString() && !value.isNull())) {
                throw new InvalidJsonRequest(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED");
            }
        }

        // 字段缺失或为 null 时，交给业务校验生成对应字段的必填提示。
        return body;
    }

    private boolean isAuthenticated() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    private ResponseEntity<AuthError> invalidFields(Map<String, String> fields) {
        return ResponseEntity.badRequest()
                .cacheControl(CacheControl.noStore()).body(new AuthError("VALIDATION_FAILED", fields));
    }

    private ResponseEntity<AuthError> rateLimited(HttpServletRequest request, RateLimit limit) {
        request.setAttribute(AuthRequestFilter.RATE_LIMIT_ATTRIBUTE, limit.type());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.RETRY_AFTER, Long.toString(limit.retryAfterSeconds()))
                .body(new AuthError("RATE_LIMITED"));
    }

    private boolean acceptsJson(String contentType) {
        try {
            return contentType != null && MediaType.APPLICATION_JSON.includes(MediaType.parseMediaType(contentType));
        } catch (InvalidMediaTypeException exception) {
            return false;
        }
    }

    private ResponseEntity<AuthError> error(HttpStatus status, String code) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(new AuthError(code));
    }

    // readJsonBody 发现请求格式有问题时，Spring 调用这里返回对应的 HTTP 错误。
    @ExceptionHandler(InvalidJsonRequest.class)
    ResponseEntity<AuthError> invalidJson(InvalidJsonRequest exception) {
        return error(exception.status, exception.getMessage());
    }

    private static final class InvalidJsonRequest extends RuntimeException {
        private final HttpStatus status;

        private InvalidJsonRequest(HttpStatus status, String code) {
            super(code);
            this.status = status;
        }
    }
}
