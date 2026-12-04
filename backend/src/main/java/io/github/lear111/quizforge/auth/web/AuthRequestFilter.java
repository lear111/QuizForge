package io.github.lear111.quizforge.auth.web;

import java.io.IOException;
import java.util.UUID;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.filter.OncePerRequestFilter;

import tools.jackson.databind.ObjectMapper;

final class AuthRequestFilter extends OncePerRequestFilter {

    static final String RATE_LIMIT_ATTRIBUTE = AuthRequestFilter.class.getName() + ".rateLimit";
    private static final Logger LOG = LoggerFactory.getLogger(AuthRequestFilter.class);
    private static final String REQUEST_ID = "X-Request-Id";
    private final ObjectMapper json;

    AuthRequestFilter(ObjectMapper json) {
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String requestId = UUID.randomUUID().toString();
        response.setHeader(REQUEST_ID, requestId);
        int status = HttpStatus.INTERNAL_SERVER_ERROR.value();
        try {
            chain.doFilter(request, response);
            status = response.getStatus();
        } catch (ServletException | RuntimeException exception) {
            if (response.isCommitted() || !storageUnavailable(exception)) {
                throw exception;
            }
            response.reset();
            response.setHeader(REQUEST_ID, requestId);
            status = HttpStatus.SERVICE_UNAVAILABLE.value();
            AuthWebSecurity.writeError(response, json, HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE");
        } finally {
            String operation = switch (request.getServletPath()) {
                case "/api/v1/auth/register" -> "register";
                case "/api/v1/auth/login" -> "login";
                case "/api/v1/auth/session" -> "session";
                case "/api/v1/auth/logout" -> "logout";
                default -> "unknown";
            };
            LOG.info("Authentication request id={} operation={} status={} rateLimit={}",
                    requestId, operation, status, request.getAttribute(RATE_LIMIT_ATTRIBUTE));
        }
    }

    private boolean storageUnavailable(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof DataAccessResourceFailureException
                    || cause instanceof TransientDataAccessException
                    || cause instanceof CannotCreateTransactionException) {
                return true;
            }
        }
        return false;
    }
}
