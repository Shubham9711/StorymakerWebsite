package com.storymaker.dto;

import com.storymaker.entity.User;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

/**
 * Admin-facing User response DTO.
 *
 * Why a separate admin DTO (not reusing the auth response)?
 * The auth response is designed for the authenticated user to see their own data.
 * The admin DTO exposes additional management fields (enabled status, createdAt)
 * while still excluding the password hash — which must NEVER appear in any response.
 *
 * The password field doesn't even exist on this DTO — a future developer can't
 * accidentally add it to the from() mapping.
 */
@Data
@Builder
public class AdminUserResponse {

    private UUID id;
    private String username;
    private String email;
    private String role;
    private boolean enabled;
    private Instant createdAt;
    private Instant updatedAt;

    // Story/video counts — populated separately by AdminService to avoid N+1 queries
    private long storyCount;
    private long videoCount;

    public static AdminUserResponse from(User user) {
        return AdminUserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .role(user.getRole().name())
                .enabled(user.isEnabled())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .storyCount(0L)   // Populated in AdminService
                .videoCount(0L)
                .build();
    }
}
