package io.github.lear111.quizforge.auth.domain;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

public final class RegistrationValidator {

    private static final Pattern OUTER_WHITESPACE =
            Pattern.compile("\\A\\p{IsWhite_Space}+|\\p{IsWhite_Space}+\\z");
    private static final Pattern USERNAME_CHARACTERS = Pattern.compile("[A-Za-z0-9_]+");

    private RegistrationValidator() {
    }

    public static Result validate(String rawUsername, String password, String confirmPassword) {
        Result credentials = validateCredentials(rawUsername, password);
        Map<String, String> errors = new LinkedHashMap<>(credentials.errors());
        if (confirmPassword == null || confirmPassword.isEmpty()) {
            errors.put("confirmPassword", "REQUIRED");
        } else if (!confirmPassword.equals(password)) {
            errors.put("confirmPassword", "MISMATCH");
        }
        return new Result(credentials.username(), Map.copyOf(errors));
    }

    public static Result validateCredentials(String rawUsername, String password) {
        String username = rawUsername == null
                ? ""
                : OUTER_WHITESPACE.matcher(rawUsername).replaceAll("");
        Map<String, String> errors = new LinkedHashMap<>();

        if (username.isEmpty()) {
            errors.put("username", "REQUIRED");
        } else if (!USERNAME_CHARACTERS.matcher(username).matches()) {
            errors.put("username", "FORMAT");
        } else if (username.length() < 3 || username.length() > 32) {
            errors.put("username", "LENGTH");
        }

        if (password == null || password.isEmpty()) {
            errors.put("password", "REQUIRED");
        } else if (password.codePoints().anyMatch(cp ->
                cp >= Character.MIN_SURROGATE && cp <= Character.MAX_SURROGATE)) {
            errors.put("password", "INVALID_CHARACTER");
        } else {
            int length = password.codePointCount(0, password.length());
            if (length < 15 || length > 128) {
                errors.put("password", "LENGTH");
            }
        }

        return new Result(username, Map.copyOf(errors));
    }

    public record Result(String username, Map<String, String> errors) {
        public boolean isValid() {
            return errors.isEmpty();
        }
    }
}
