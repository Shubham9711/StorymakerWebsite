package com.storymaker.controller;

import com.storymaker.dto.*;
import com.storymaker.entity.User;
import com.storymaker.service.AdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Admin REST Controller.
 *
 * URL prefix: /api/v1/admin/**
 *
 * Three-layer security on every endpoint:
 *   Layer 1 — SecurityConfig: .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
 *   Layer 2 — @PreAuthorize here on the controller
 *   Layer 3 — @PreAuthorize inside AdminService methods
 *
 * Why layers 2 and 3 both? The controller annotation documents intent clearly
 * for code reviewers. The service annotation enforces even if the controller
 * annotation is accidentally removed during refactoring.
 *
 * @AuthenticationPrincipal User callingAdmin: injects the authenticated admin
 * user so we can pass their ID to AdminService for the self-action guards and
 * audit logging. No need to parse the JWT manually.
 */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin", description = "Platform management — requires ROLE_ADMIN")
@SecurityRequirement(name = "bearerAuth")
public class AdminController {

    private final AdminService adminService;

    // =========================================================================
    // Dashboard Statistics
    // =========================================================================

    /**
     * GET /api/v1/admin/stats
     * Returns aggregate counts for the admin dashboard summary cards.
     * No PII — pure numeric metrics.
     */
    @GetMapping("/stats")
    @Operation(summary = "Platform statistics", description = "Aggregate user and content counts.")
    public ResponseEntity<PlatformStatsResponse> getStats() {
        return ResponseEntity.ok(adminService.getPlatformStats());
    }

    // =========================================================================
    // User Management
    // =========================================================================

    /**
     * GET /api/v1/admin/users?page=0&size=20
     * Paginated list of all platform users with content counts.
     */
    @GetMapping("/users")
    @Operation(summary = "List all users")
    public ResponseEntity<Page<AdminUserResponse>> getAllUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int cappedSize = Math.min(size, 100);
        Page<AdminUserResponse> users = adminService.getAllUsers(
                PageRequest.of(page, cappedSize, Sort.by("createdAt").descending())
        );
        return ResponseEntity.ok(users);
    }

    /**
     * GET /api/v1/admin/users/{id}
     * Detailed view of a single user with their story and video counts.
     */
    @GetMapping("/users/{id}")
    @Operation(summary = "Get user details")
    public ResponseEntity<AdminUserResponse> getUser(@PathVariable UUID id) {
        return ResponseEntity.ok(adminService.getUserById(id));
    }

    /**
     * PATCH /api/v1/admin/users/{id}/disable
     * Soft-disables a user account. Their content is preserved.
     * PATCH (not DELETE) because we're modifying a field, not deleting the resource.
     */
    @PatchMapping("/users/{id}/disable")
    @Operation(
        summary = "Disable a user account",
        description = "Prevents login. Content is preserved. Cannot be used on your own account."
    )
    public ResponseEntity<AdminUserResponse> disableUser(
            @PathVariable UUID id,
            @AuthenticationPrincipal User callingAdmin
    ) {
        return ResponseEntity.ok(adminService.disableUser(id, callingAdmin.getId()));
    }

    /**
     * PATCH /api/v1/admin/users/{id}/enable
     * Re-activates a previously disabled user account.
     */
    @PatchMapping("/users/{id}/enable")
    @Operation(summary = "Enable a disabled user account")
    public ResponseEntity<AdminUserResponse> enableUser(
            @PathVariable UUID id,
            @AuthenticationPrincipal User callingAdmin
    ) {
        return ResponseEntity.ok(adminService.enableUser(id, callingAdmin.getId()));
    }

    /**
     * DELETE /api/v1/admin/users/{id}
     * Permanently deletes a user and ALL their content via DB cascade.
     * Irreversible. Cannot delete admin accounts or yourself.
     */
    @DeleteMapping("/users/{id}")
    @Operation(
        summary = "Permanently delete a user",
        description = "Deletes the user and all their stories/videos. Irreversible. Cannot delete admins."
    )
    public ResponseEntity<Void> deleteUser(
            @PathVariable UUID id,
            @AuthenticationPrincipal User callingAdmin
    ) {
        adminService.deleteUser(id, callingAdmin.getId());
        return ResponseEntity.noContent().build();
    }

    // =========================================================================
    // Content Management
    // =========================================================================

    /**
     * GET /api/v1/admin/stories?page=0&size=20
     * All platform stories with owner info — for content moderation.
     */
    @GetMapping("/stories")
    @Operation(summary = "List all stories (all users)")
    public ResponseEntity<Page<AdminStoryResponse>> getAllStories(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int cappedSize = Math.min(size, 100);
        return ResponseEntity.ok(adminService.getAllStories(
                PageRequest.of(page, cappedSize, Sort.by("createdAt").descending())
        ));
    }

    /**
     * DELETE /api/v1/admin/stories/{id}
     * Moderates content by deleting any story regardless of owner.
     */
    @DeleteMapping("/stories/{id}")
    @Operation(summary = "Delete any story (content moderation)")
    public ResponseEntity<Void> deleteStory(
            @PathVariable UUID id,
            @AuthenticationPrincipal User callingAdmin
    ) {
        adminService.deleteStory(id, callingAdmin.getId());
        return ResponseEntity.noContent().build();
    }

    /**
     * GET /api/v1/admin/videos?page=0&size=20
     */
    @GetMapping("/videos")
    @Operation(summary = "List all videos (all users)")
    public ResponseEntity<Page<AdminVideoResponse>> getAllVideos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int cappedSize = Math.min(size, 100);
        return ResponseEntity.ok(adminService.getAllVideos(
                PageRequest.of(page, cappedSize, Sort.by("createdAt").descending())
        ));
    }

    /**
     * DELETE /api/v1/admin/videos/{id}
     */
    @DeleteMapping("/videos/{id}")
    @Operation(summary = "Delete any video (content moderation)")
    public ResponseEntity<Void> deleteVideo(
            @PathVariable UUID id,
            @AuthenticationPrincipal User callingAdmin
    ) {
        adminService.deleteVideo(id, callingAdmin.getId());
        return ResponseEntity.noContent().build();
    }
}
