package com.storymaker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Request DTO for POST /api/v1/stories/generate
 *
 * Input sanitization strategy:
 * - @Size caps the prompt length — prevents prompt injection payloads that would
 *   blow up LLM token budgets or cause excessively long responses.
 * - @Pattern on genre uses an allowlist — rejects anything not in our predefined
 *   set. This prevents injection of arbitrary genre strings into the LLM system prompt.
 *   An allowlist is always safer than a denylist for user-controlled data that
 *   flows into AI prompts.
 * - @NotBlank ensures whitespace-only inputs are rejected early.
 */
@Data
public class StoryGenerateRequest {

    @NotBlank(message = "Prompt is required.")
    @Size(
        min = 10,
        max = 500,
        message = "Prompt must be between 10 and 500 characters."
    )
    private String prompt;

    /**
     * Genre allowlist — only these exact values are passed to the AI service.
     * Any other value is rejected with 400 Bad Request before the AI service is called.
     */
    @Pattern(
        regexp = "^(general|fantasy|sci-fi|thriller|romance|mystery|horror|adventure)$",
        message = "Genre must be one of: general, fantasy, sci-fi, thriller, romance, mystery, horror, adventure."
    )
    private String genre = "general";
}
