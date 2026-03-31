package com.storymaker.dto;

import lombok.Builder;
import lombok.Data;

/**
 * Platform-wide statistics DTO for the admin dashboard summary cards.
 *
 * These are aggregate counts — no PII, no content. Safe to display prominently
 * in the admin UI without additional access control concern.
 */
@Data
@Builder
public class PlatformStatsResponse {

    // User metrics
    private long totalUsers;
    private long activeUsers;       // enabled = true
    private long disabledUsers;

    // Story metrics
    private long totalStories;
    private long completedStories;
    private long failedStories;
    private long pendingStories;    // Still generating

    // Video metrics
    private long totalVideos;
    private long completedVideos;
    private long failedVideos;
    private long processingVideos;  // In-flight video jobs
}
