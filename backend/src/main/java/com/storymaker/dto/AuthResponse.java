package com.storymaker.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response DTO returned after successful login or token refresh.
 *
 * Why return both access AND refresh tokens?
 * - Access token (15 min): short-lived, sent with every API request in Authorization header.
 * - Refresh token (7 days): long-lived, stored in HttpOnly cookie or secure storage,
 *   used ONLY to get a new access token when it expires.
 *
 * This pattern means a stolen access token expires quickly. A stolen refresh token
 * can be invalidated server-side (future: store in DB with a revocation flag).
 *
 * We include user metadata (username, role) to save the Angular app an extra
 * /api/v1/auth/me call on login.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {
    private String accessToken;
    private String refreshToken;
    private String tokenType;
    private long expiresIn;     // Access token TTL in seconds (for Angular to schedule refresh)
    private String userId;
    private String username;
    private String email;
    private String role;
}
