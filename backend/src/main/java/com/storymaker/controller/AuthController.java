package com.storymaker.controller;

import com.storymaker.dto.AuthResponse;
import com.storymaker.dto.LoginRequest;
import com.storymaker.dto.RefreshTokenRequest;
import com.storymaker.dto.RegisterRequest;
import com.storymaker.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Authentication REST controller.
 *
 * URL prefix: /api/v1/auth
 * All routes are PUBLIC (permitted in SecurityConfig.antMatchers).
 *
 * Why /api/v1/ prefix?
 * The "v1" enables non-breaking API evolution — we can introduce /api/v2/auth
 * with a different token format without breaking existing clients.
 *
 * ResponseEntity<AuthResponse> (not just AuthResponse):
 * We need control over the HTTP status code. Register returns 201 Created
 * (not 200 OK) — this is the semantically correct status for resource creation
 * and what REST clients and API gateways expect.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Register, login, and token refresh endpoints")
public class AuthController {

    private final AuthService authService;

    /**
     * POST /api/v1/auth/register
     * Creates a new user account and returns tokens (auto-login after registration).
     *
     * @Valid triggers DTO validation (MethodArgumentNotValidException on failure → 400)
     */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new user", description = "Creates a new account with ROLE_USER.")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * POST /api/v1/auth/login
     * Authenticates with email + password, returns JWT access and refresh tokens.
     * Returns 200 OK on success, 401 Unauthorized on failure (handled by GlobalExceptionHandler).
     */
    @PostMapping("/login")
    @Operation(summary = "Login", description = "Authenticate with email/password. Returns JWT tokens.")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(response);
    }

    /**
     * POST /api/v1/auth/refresh
     * Exchanges a valid refresh token for a new access token.
     * Called automatically by the Angular HTTP interceptor when a 401 is received.
     */
    @PostMapping("/refresh")
    @Operation(summary = "Refresh access token", description = "Use a refresh token to get a new access token.")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        AuthResponse response = authService.refresh(request);
        return ResponseEntity.ok(response);
    }
}
