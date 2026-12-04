package io.github.lear111.quizforge.auth.domain;

public class UsernameTakenException extends RuntimeException {

    public UsernameTakenException(Throwable cause) {
        super("Username is already in use", cause);
    }
}