package com.storymaker.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.util.UUID;

/**
 * Request DTO for POST /api/v1/videos/generate
 */
@Data
public class VideoGenerateRequest {

    @NotBlank(message = "Prompt is required.")
    @Size(
        min = 10,
        max = 300,
        message = "Video prompt must be between 10 and 300 characters."
    )
    private String prompt;

    @Min(value = 2, message = "Duration must be at least 2 seconds.")
    @Max(value = 10, message = "Duration cannot exceed 10 seconds.")
    private int durationSeconds = 4;

    /**
     * Optional: if the video is generated from an existing story,
     * the frontend passes the story's ID so we can link them.
     */
    private UUID storyId;
}
