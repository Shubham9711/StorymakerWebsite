package com.storymaker.dto;

import com.storymaker.entity.GenerationStatus;
import com.storymaker.entity.Story;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

/**
 * Response DTO for Story endpoints.
 *
 * Why a DTO (not returning the Story entity directly)?
 * 1. The entity has a @ManyToOne User — serializing it would expose password hashes.
 * 2. We control exactly what fields the client sees — adding @JsonIgnore to the entity
 *    is fragile and gets missed. The DTO is explicit.
 * 3. We can add computed fields (like 'isComplete') or rename fields for the API
 *    without changing the DB schema.
 *
 * The static factory method Story → StoryResponse keeps the mapping in one place.
 */
@Data
@Builder
public class StoryResponse {

    private UUID id;
    private String title;
    private String prompt;
    private String genre;
    private String storyText;
    private GenerationStatus status;
    private String modelUsed;
    private Integer tokenCount;
    private String errorMessage;
    private Instant createdAt;
    private Instant updatedAt;

    /**
     * Maps a Story entity to a StoryResponse DTO.
     * Called in the service layer — controllers only handle DTOs, never entities.
     */
    public static StoryResponse from(Story story) {
        return StoryResponse.builder()
                .id(story.getId())
                .title(story.getTitle())
                .prompt(story.getPrompt())
                .genre(story.getGenre())
                .storyText(story.getStoryText())
                .status(story.getStatus())
                .modelUsed(story.getModelUsed())
                .tokenCount(story.getTokenCount())
                .errorMessage(story.getErrorMessage())
                .createdAt(story.getCreatedAt())
                .updatedAt(story.getUpdatedAt())
                .build();
    }
}
