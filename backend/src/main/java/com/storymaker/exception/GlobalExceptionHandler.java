package com.storymaker.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Centralized exception handler for all REST controllers.
 *
 * Why @RestControllerAdvice (not try-catch in every controller)?
 * - Single source of truth for error response shape
 * - No duplicated error handling code
 * - Consistent JSON error structure across all endpoints
 * - Internal details (stack traces, DB errors) are NEVER leaked to clients
 *
 * We use Spring's ProblemDetail (RFC 9457) for the error response format.
 * This is the modern standard — it's what Spring Boot 3 returns by default
 * and what OpenAPI tooling understands natively.
 *
 * Error response shape:
 * {
 *   "type": "about:blank",
 *   "title": "Bad Request",
 *   "status": 400,
 *   "detail": "Human-readable message",
 *   "instance": "/api/v1/auth/register",
 *   "timestamp": "2024-01-15T10:30:00Z",
 *   "errors": { "field": "error message" }   // only on validation failures
 * }
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /**
     * Handles our own ApiException — clean business logic errors.
     */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ProblemDetail> handleApiException(ApiException ex) {
        log.warn("API exception: {} {}", ex.getStatus(), ex.getMessage());
        ProblemDetail problem = buildProblemDetail(ex.getStatus(), ex.getMessage());
        return ResponseEntity.status(ex.getStatus()).body(problem);
    }

    /**
     * Handles @Valid annotation failures on request DTOs.
     * Collects ALL field errors into a single response — no round-trips needed.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidationException(
            MethodArgumentNotValidException ex) {

        Map<String, String> fieldErrors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .collect(Collectors.toMap(
                        FieldError::getField,
                        fe -> fe.getDefaultMessage() != null ? fe.getDefaultMessage() : "Invalid value",
                        // If multiple errors on same field, keep the first
                        (existing, replacement) -> existing
                ));

        log.warn("Validation failed: {}", fieldErrors);

        ProblemDetail problem = buildProblemDetail(
                HttpStatus.BAD_REQUEST,
                "Request validation failed. See 'errors' for details."
        );
        problem.setProperty("errors", fieldErrors);
        return ResponseEntity.badRequest().body(problem);
    }

    /**
     * Handles Spring Security's authentication failure (wrong password, unknown user).
     * We return the SAME message for both cases — never reveal whether an email exists.
     * This prevents user enumeration attacks.
     */
    @ExceptionHandler({BadCredentialsException.class, DisabledException.class})
    public ResponseEntity<ProblemDetail> handleAuthException(Exception ex) {
        log.warn("Authentication failed: {}", ex.getMessage());
        ProblemDetail problem = buildProblemDetail(
                HttpStatus.UNAUTHORIZED,
                "Invalid email or password."    // Deliberately vague
        );
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problem);
    }

    /**
     * Handles @PreAuthorize failures — authenticated but not authorized.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex) {
        log.warn("Access denied: {}", ex.getMessage());
        ProblemDetail problem = buildProblemDetail(
                HttpStatus.FORBIDDEN,
                "You do not have permission to access this resource."
        );
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem);
    }

    /**
     * Catch-all for unexpected exceptions.
     * Logs the full stack trace internally but returns a generic message to the client.
     * This is the critical security boundary — no internal detail leaks out.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleGenericException(Exception ex) {
        log.error("Unhandled exception: {}", ex.getMessage(), ex);
        ProblemDetail problem = buildProblemDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected error occurred. Please try again later."
        );
        return ResponseEntity.internalServerError().body(problem);
    }

    private ProblemDetail buildProblemDetail(HttpStatus status, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("about:blank"));
        problem.setProperty("timestamp", Instant.now().toString());
        return problem;
    }
}
