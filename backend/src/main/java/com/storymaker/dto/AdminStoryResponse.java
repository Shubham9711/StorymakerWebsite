package com.storymaker.dto;

import com.storymaker.entity.GenerationStatus;
import com.storymaker.entity.Story;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

/**
 * Admin-facing Story DTO — includes owner information for the management table.
 * Regular users see StoryResponse (no owner info). Admins see this.
 */
@Data
@Builder
public class AdminStoryResponse {

    private UUID id;
    private String title;
    private String prompt;
    private String genre;
    private GenerationStatus status;
    private String modelUsed;
    private Integer tokenCount;
    private String errorMessage;
    private Instant createdAt;

    // Owner info — excluded from the regular user-facing StoryResponse
    private UUID ownerId;
    private String ownerUsername;
    private String ownerEmail;

    public static AdminStoryResponse from(Story story) {
        return AdminStoryResponse.builder()
                .id(story.getId())
                .title(story.getTitle())
                .prompt(story.getPrompt())
                .genre(story.getGenre())
                .status(story.getStatus())
                .modelUsed(story.getModelUsed())
                .tokenCount(story.getTokenCount())
                .errorMessage(story.getErrorMessage())
                .createdAt(story.getCreatedAt())
                // User is LAZY — accessed here within an open @Transactional context
                .ownerId(story.getUser().getId())
                .ownerUsername(story.getUser().getUsername())
                .ownerEmail(story.getUser().getEmail())
                .build();
    }
}
