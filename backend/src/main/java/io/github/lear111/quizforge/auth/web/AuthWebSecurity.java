package io.github.lear111.quizforge.auth.web;

import java.io.IOException;
import java.time.Clock;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.session.web.http.SessionRepositoryFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import tools.jackson.databind.ObjectMapper;

@Configuration(proxyBeanMethods = false)
class AuthWebSecurity {

    static final String SESSION_CHALLENGE = "Session realm=\"QuizForge\"";

    @Bean
    Clock authClock() {
        return Clock.systemUTC();
    }

    @Bean
    CsrfTokenRepository csrfTokens() {
        return new HttpSessionCsrfTokenRepository();
    }

    @Bean
    FilterRegistrationBean<AuthRequestFilter> authRequests(ObjectMapper json) {
        var filter = new FilterRegistrationBean<>(new AuthRequestFilter(json));
        filter.addUrlPatterns("/api/v1/auth/*");
        filter.setOrder(SessionRepositoryFilter.DEFAULT_ORDER - 1);
        return filter;
    }

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, ObjectMapper json,
            AuthSessions sessions, CsrfTokenRepository csrfTokens) throws Exception {
        return http
                .securityMatcher("/api/**")
                // 访客可以查询会话、注册和登录。下面的 CSRF 检查仍然保护写请求。
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/session").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login",
                                "/api/v1/auth/logout").permitAll()
                        .anyRequest().authenticated())
                .securityContext(context -> context
                        .securityContextRepository(new RequestAttributeSecurityContextRepository()))
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokens))
                .addFilterAfter(new SessionAuthenticationFilter(sessions), SecurityContextHolderFilter.class)
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) -> {
                            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, SESSION_CHALLENGE);
                            writeError(response, json, HttpStatus.UNAUTHORIZED,
                                    AuthSessions.unauthenticatedCode(request));
                        })
                        .accessDeniedHandler((request, response, exception) -> {
                            String code = exception instanceof CsrfException ? "CSRF_INVALID" : "FORBIDDEN";
                            writeError(response, json, HttpStatus.FORBIDDEN, code);
                        }))
                .build();
    }

    static void writeError(
            HttpServletResponse response, ObjectMapper json, HttpStatus status, String code
    ) throws IOException {
        response.setStatus(status.value());
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getOutputStream(), new AuthError(code));
    }

    private static final class SessionAuthenticationFilter extends OncePerRequestFilter {

        private final AuthSessions sessions;

        private SessionAuthenticationFilter(AuthSessions sessions) {
            this.sessions = sessions;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            // 每次请求都从会话恢复身份。控制器通过 SecurityContextHolder 读取这个身份。
            AuthSessions.SessionIdentity identity = sessions.read(request);
            if (identity != null) {
                SecurityContextHolder.getContext().setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(identity, null, List.of()));
            }
            chain.doFilter(request, response);
        }
    }
}
