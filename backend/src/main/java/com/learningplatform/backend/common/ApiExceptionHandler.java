package com.learningplatform.backend.common;

import java.net.URI;
import java.util.NoSuchElementException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import com.learningplatform.backend.auth.TooManyAttemptsException;
import com.learningplatform.backend.lesson.LessonLockedException;
import com.learningplatform.backend.media.InvalidSignedUrlException;

/**
 * Translates exceptions into RFC 7807 Problem Details, per the project's API
 * error format requirement.
 *
 * <p>Authentication exceptions thrown here are the ones {@code AuthController}
 * raises by calling {@code AuthenticationManager.authenticate(...)} directly
 * (inside the DispatcherServlet) - distinct from the filter-chain-level 401s
 * in {@code ProblemDetailAuthenticationEntryPoint}, which never reach this
 * advice at all.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(NoSuchElementException.class)
    public ProblemDetail handleNotFound(NoSuchElementException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Resource not found");
        problem.setType(URI.create("https://learning-platform.example/problems/not-found"));
        return problem;
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ProblemDetail handleInvalidRequest(InvalidRequestException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Invalid request");
        problem.setType(URI.create("https://learning-platform.example/problems/invalid-request"));
        return problem;
    }

    @ExceptionHandler(LessonLockedException.class)
    public ProblemDetail handleLessonLocked(LessonLockedException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        problem.setTitle("Lesson locked");
        problem.setType(URI.create("https://learning-platform.example/problems/lesson-locked"));
        problem.setProperty("reason", ex.getReason());
        return problem;
    }

    @ExceptionHandler(InvalidSignedUrlException.class)
    public ProblemDetail handleInvalidSignedUrl(InvalidSignedUrlException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        problem.setTitle("Invalid download link");
        problem.setType(URI.create("https://learning-platform.example/problems/invalid-signed-url"));
        return problem;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail handleUploadTooLarge(MaxUploadSizeExceededException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONTENT_TOO_LARGE,
                "The uploaded file is too large.");
        problem.setTitle("File too large");
        problem.setType(URI.create("https://learning-platform.example/problems/file-too-large"));
        return problem;
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ProblemDetail handleBadCredentials(BadCredentialsException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED,
                "Invalid email or password.");
        problem.setTitle("Authentication failed");
        problem.setType(URI.create("https://learning-platform.example/problems/invalid-credentials"));
        return problem;
    }

    @ExceptionHandler(DisabledException.class)
    public ProblemDetail handleDisabled(DisabledException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,
                "This account has not been activated yet.");
        problem.setTitle("Account pending activation");
        problem.setType(URI.create("https://learning-platform.example/problems/account-pending"));
        return problem;
    }

    @ExceptionHandler(LockedException.class)
    public ProblemDetail handleLocked(LockedException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,
                "This account has been suspended.");
        problem.setTitle("Account suspended");
        problem.setType(URI.create("https://learning-platform.example/problems/account-suspended"));
        return problem;
    }

    @ExceptionHandler(TooManyAttemptsException.class)
    public ProblemDetail handleTooManyAttempts(TooManyAttemptsException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        problem.setTitle("Too many attempts");
        problem.setType(URI.create("https://learning-platform.example/problems/rate-limited"));
        return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "One or more fields are invalid.");
        problem.setTitle("Validation failed");
        problem.setType(URI.create("https://learning-platform.example/problems/validation"));
        problem.setProperty("errors", ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .toList());
        return problem;
    }
}
