package io.github.lear111.quizforge.auth.application;

public record RateLimit(long retryAfterSeconds, Type type) implements RegisterUser.Result, LoginUser.Result {
    public enum Type {
        REGISTRATION_SOURCE,
        LOGIN_SOURCE,
        LOGIN_USERNAME,
        LOGIN_SOURCE_AND_USERNAME
    }
}
