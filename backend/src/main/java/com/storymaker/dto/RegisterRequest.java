package com.storymaker.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

/**
 * DTO for POST /api/v1/auth/register.
 *
 * Why a DTO (not exposing the User entity directly)?
 * The User entity has fields the client must never set (id, role, createdAt, enabled).
 * A DTO acts as a contract: exactly these fields, validated exactly this way.
 * If we ever change the entity internals, the API contract stays stable.
 *
 * Validation annotations run via @Valid in the controller BEFORE any service logic.
 * This enforces the "validate at system boundaries" principle — bad data never
 * reaches the database layer.
 */
@Data
public class RegisterRequest {

    @NotBlank(message = "Username is required.")
    @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters.")
    @Pattern(
        regexp = "^[a-zA-Z0-9_]+$",
        message = "Username may only contain letters, numbers, and underscores."
    )
    private String username;

    @NotBlank(message = "Email is required.")
    @Email(message = "Please provide a valid email address.")
    @Size(max = 255)
    private String email;

    @NotBlank(message = "Password is required.")
    @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters.")
    @Pattern(
        regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).*$",
        message = "Password must contain at least one uppercase letter, one lowercase letter, and one digit."
    )
    private String password;
}
