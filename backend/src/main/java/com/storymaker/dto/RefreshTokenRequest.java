package com.storymaker.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * DTO for POST /api/v1/auth/refresh.
 * The client sends the refresh token to obtain a new access token.
 */
@Data
public class RefreshTokenRequest {

    @NotBlank(message = "Refresh token is required.")
    private String refreshToken;
}
