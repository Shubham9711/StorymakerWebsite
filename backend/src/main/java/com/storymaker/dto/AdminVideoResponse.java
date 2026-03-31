package com.storymaker.dto;

import com.storymaker.entity.GenerationStatus;
import com.storymaker.entity.Video;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

/**
 * Admin-facing Video DTO — includes owner information.
 */
@Data
@Builder
public class AdminVideoResponse {

    private UUID id;
    private String prompt;
    private int durationSecs;
    private GenerationStatus status;
    private String videoUrl;
    private String aiJobId;
    private String errorMessage;
    private Instant createdAt;

    private UUID ownerId;
    private String ownerUsername;
    private String ownerEmail;

    public static AdminVideoResponse from(Video video) {
        return AdminVideoResponse.builder()
                .id(video.getId())
                .prompt(video.getPrompt())
                .durationSecs(video.getDurationSecs())
                .status(video.getStatus())
                .videoUrl(video.getVideoUrl())
                .aiJobId(video.getAiJobId())
                .errorMessage(video.getErrorMessage())
                .createdAt(video.getCreatedAt())
                .ownerId(video.getUser().getId())
                .ownerUsername(video.getUser().getUsername())
                .ownerEmail(video.getUser().getEmail())
                .build();
    }
}
