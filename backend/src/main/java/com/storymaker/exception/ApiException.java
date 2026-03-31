package com.storymaker.exception;

import org.springframework.http.HttpStatus;

/**
 * Base checked exception for all application-level errors.
 *
 * Carrying an HttpStatus inside the exception lets the GlobalExceptionHandler
 * map the exception to the correct HTTP status code without a giant if-else chain.
 * The message is safe to expose to the client (no stack traces, no internal details).
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
