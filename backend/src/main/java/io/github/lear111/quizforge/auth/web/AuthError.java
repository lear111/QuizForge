package io.github.lear111.quizforge.auth.web;

import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

record AuthError(
        String code,
        String serverTime,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, String> fields
) {

    AuthError(String code) {
        this(code, Map.of());
    }

    AuthError(String code, Instant time) {
        this(code, time.toString(), Map.of());
    }

    AuthError(String code, Map<String, String> fields) {
        this(code, Instant.now().toString(), fields);
    }
}
