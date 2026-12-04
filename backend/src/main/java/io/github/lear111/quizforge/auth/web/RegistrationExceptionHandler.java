package io.github.lear111.quizforge.auth.web;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.transaction.CannotCreateTransactionException;

import io.github.lear111.quizforge.auth.application.RegisterUser;

@RestControllerAdvice(basePackageClasses = RegistrationExceptionHandler.class)
public class RegistrationExceptionHandler {

    @ExceptionHandler(RegisterUser.UsernameTaken.class)
    ResponseEntity<AuthError> usernameTaken() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .cacheControl(CacheControl.noStore())
                .body(new AuthError("USERNAME_TAKEN"));
    }

    @ExceptionHandler({
            CannotCreateTransactionException.class,
            DataAccessResourceFailureException.class,
            TransientDataAccessException.class
    })
    ResponseEntity<AuthError> storageUnavailable() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .cacheControl(CacheControl.noStore())
                .body(new AuthError("SERVICE_UNAVAILABLE"));
    }
}
