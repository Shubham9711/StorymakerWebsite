package com.storymaker.service;

import com.storymaker.dto.*;
import com.storymaker.entity.GenerationStatus;
import com.storymaker.entity.Role;
import com.storymaker.entity.User;
import com.storymaker.exception.ApiException;
import com.storymaker.repository.StoryRepository;
import com.storymaker.repository.UserRepository;
import com.storymaker.repository.VideoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Admin Service — platform management operations.
 *
 * Security: @PreAuthorize("hasRole('ADMIN')") is on EVERY public method here.
 * This is the second security layer (after the URL pattern in SecurityConfig).
 * Defense-in-depth: if a future developer adds a new route that mistakenly
 * bypasses the URL matcher, method-level security still blocks non-admins.
 *
 * Critical operations and their safeguards:
 *
 * 1. disableUser / deleteUser — an admin must not be able to disable or delete
 *    themselves. This would lock them out of the platform entirely.
 *    We check: targetUserId != callingAdminId.
 *
 * 2. deleteUser cascades to all their stories and videos via FK ON DELETE CASCADE
 *    defined in the Flyway migration. No orphan cleanup needed in Java.
 *
 * 3. getStats uses countByStatus queries — these are single COUNT(*) SQL statements,
 *    not loading all records into memory.
 *
 * 4. All write operations are @Transactional — if any step fails, the DB rolls back.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AdminService {

    private final UserRepository userRepository;
    private final StoryRepository storyRepository;
    private final VideoRepository videoRepository;

    // =========================================================================
    // Platform Statistics
    // =========================================================================

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public PlatformStatsResponse getPlatformStats() {
        return PlatformStatsResponse.builder()
                // Users
                .totalUsers(userRepository.count())
                .activeUsers(userRepository.countByEnabled(true))
                .disabledUsers(userRepository.countByEnabled(false))
                // Stories
                .totalStories(storyRepository.count())
                .completedStories(storyRepository.countByStatus(GenerationStatus.COMPLETED))
                .failedStories(storyRepository.countByStatus(GenerationStatus.FAILED))
                .pendingStories(storyRepository.countByStatus(GenerationStatus.PENDING)
                        + storyRepository.countByStatus(GenerationStatus.PROCESSING))
                // Videos
                .totalVideos(videoRepository.count())
                .completedVideos(videoRepository.countByStatus(GenerationStatus.COMPLETED))
                .failedVideos(videoRepository.countByStatus(GenerationStatus.FAILED))
                .processingVideos(videoRepository.countByStatus(GenerationStatus.PROCESSING)
                        + videoRepository.countByStatus(GenerationStatus.PENDING))
                .build();
    }

    // =========================================================================
    // User Management
    // =========================================================================

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<AdminUserResponse> getAllUsers(Pageable pageable) {
        return userRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(user -> {
                    AdminUserResponse dto = AdminUserResponse.from(user);
                    // Populate content counts per user — single COUNT query each
                    dto.setStoryCount(storyRepository.countByUserId(user.getId()));
                    dto.setVideoCount(videoRepository.countByUserId(user.getId()));
                    return dto;
                });
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public AdminUserResponse getUserById(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException("User not found.", HttpStatus.NOT_FOUND));

        AdminUserResponse dto = AdminUserResponse.from(user);
        dto.setStoryCount(storyRepository.countByUserId(userId));
        dto.setVideoCount(videoRepository.countByUserId(userId));
        return dto;
    }

    /**
     * Disables a user account — they can no longer log in.
     * Their content is preserved (not deleted).
     *
     * Why soft-disable instead of hard-delete?
     * Disabling is reversible. If an admin mistakenly disables an innocent user,
     * they can re-enable them without data loss. Hard delete is permanent.
     * Admins should use deleteUser() only when they're certain.
     *
     * Self-disable guard: an admin cannot disable themselves — this would lock
     * them out of the admin panel with no way to recover.
     */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public AdminUserResponse disableUser(UUID targetUserId, UUID callingAdminId) {
        guardAgainstSelfAction(targetUserId, callingAdminId, "disable");

        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ApiException("User not found.", HttpStatus.NOT_FOUND));

        if (!user.isEnabled()) {
            throw new ApiException("User is already disabled.", HttpStatus.CONFLICT);
        }

        user.setEnabled(false);
        User saved = userRepository.save(user);
        log.warn("User {} ({}) disabled by admin {}", saved.getUsername(), saved.getEmail(), callingAdminId);

        return AdminUserResponse.from(saved);
    }

    /**
     * Re-enables a previously disabled user account.
     */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public AdminUserResponse enableUser(UUID targetUserId, UUID callingAdminId) {
        guardAgainstSelfAction(targetUserId, callingAdminId, "enable");

        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ApiException("User not found.", HttpStatus.NOT_FOUND));

        if (user.isEnabled()) {
            throw new ApiException("User is already active.", HttpStatus.CONFLICT);
        }

        user.setEnabled(true);
        User saved = userRepository.save(user);
        log.info("User {} ({}) re-enabled by admin {}", saved.getUsername(), saved.getEmail(), callingAdminId);

        return AdminUserResponse.from(saved);
    }

    /**
     * Permanently deletes a user and ALL their content (cascaded via FK).
     * This is irreversible. Logged at WARN level for audit trail.
     *
     * Additional guard: cannot delete another ADMIN account. Only a super-admin
     * pattern (e.g. a seed admin) would handle that — outside scope here.
     */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void deleteUser(UUID targetUserId, UUID callingAdminId) {
        guardAgainstSelfAction(targetUserId, callingAdminId, "delete");

        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ApiException("User not found.", HttpStatus.NOT_FOUND));

        if (user.getRole() == Role.ROLE_ADMIN) {
            throw new ApiException(
                    "Admin accounts cannot be deleted through this endpoint.",
                    HttpStatus.FORBIDDEN
            );
        }

        userRepository.delete(user);
        log.warn("User {} ({}) permanently deleted by admin {}", user.getUsername(), user.getEmail(), callingAdminId);
    }

    // =========================================================================
    // Content Management
    // =========================================================================

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<AdminStoryResponse> getAllStories(Pageable pageable) {
        // Fetch with JOIN to avoid N+1 on user fields accessed in AdminStoryResponse.from()
        return storyRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(AdminStoryResponse::from);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<AdminVideoResponse> getAllVideos(Pageable pageable) {
        return videoRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(AdminVideoResponse::from);
    }

    /**
     * Admin deletes any story regardless of owner.
     * Used for content moderation (inappropriate/harmful generated content).
     */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void deleteStory(UUID storyId, UUID callingAdminId) {
        var story = storyRepository.findById(storyId)
                .orElseThrow(() -> new ApiException("Story not found.", HttpStatus.NOT_FOUND));

        log.warn("Story {} (owner: {}) deleted by admin {}", storyId, story.getUser().getId(), callingAdminId);
        storyRepository.delete(story);
    }

    /**
     * Admin deletes any video regardless of owner.
     */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void deleteVideo(UUID videoId, UUID callingAdminId) {
        var video = videoRepository.findById(videoId)
                .orElseThrow(() -> new ApiException("Video not found.", HttpStatus.NOT_FOUND));

        log.warn("Video {} (owner: {}) deleted by admin {}", videoId, video.getUser().getId(), callingAdminId);
        videoRepository.delete(video);
    }

    // =========================================================================
    // Private guards
    // =========================================================================

    /**
     * Prevents an admin from performing destructive actions on their own account.
     * A disabled or deleted admin account cannot be recovered without direct DB access.
     */
    private void guardAgainstSelfAction(UUID targetId, UUID callingAdminId, String action) {
        if (targetId.equals(callingAdminId)) {
            throw new ApiException(
                    String.format("You cannot %s your own admin account.", action),
                    HttpStatus.FORBIDDEN
            );
        }
    }
}
