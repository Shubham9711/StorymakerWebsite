package com.storymaker.dto;

import com.storymaker.entity.GenerationStatus;
import com.storymaker.entity.Video;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

/**
 * Response DTO for Video endpoints.
 * storyId is included so the Angular UI can link back to the parent story.
 */
@Data
@Builder
public class VideoResponse {

    private UUID id;
    private String prompt;
    private int durationSecs;
    private GenerationStatus status;
    private String videoUrl;
    private String errorMessage;
    private UUID storyId;       // Nullable — only set if generated from a story
    private Instant createdAt;
    private Instant updatedAt;

    public static VideoResponse from(Video video) {
        return VideoResponse.builder()
                .id(video.getId())
                .prompt(video.getPrompt())
                .durationSecs(video.getDurationSecs())
                .status(video.getStatus())
                .videoUrl(video.getVideoUrl())
                .errorMessage(video.getErrorMessage())
                .storyId(video.getStory() != null ? video.getStory().getId() : null)
                .createdAt(video.getCreatedAt())
                .updatedAt(video.getUpdatedAt())
                .build();
    }
}
