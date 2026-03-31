package com.storymaker.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.util.Map;

/**
 * AI Service Client — the ONLY place in Spring Boot that talks to the Python AI service.
 *
 * Design principle: every interaction with the external AI service is encapsulated here.
 * If we replace the Python service with a direct SDK call or a different microservice,
 * we change only this class — not every service that needs AI functionality.
 *
 * Error handling strategy:
 * - 4xx from AI service → indicates a bug in our request (bad prompt after sanitization,
 *   or secret mismatch) → logged as ERROR, propagated as RuntimeException
 * - 5xx from AI service → AI service crashed or OOM → logged as ERROR, propagated
 * - Network timeout → logged as ERROR, propagated
 *
 * All exceptions are caught in the calling @Async method (StoryService, VideoService)
 * which updates the entity status to FAILED with a user-friendly message.
 *
 * We use record types for the response DTOs — they are immutable data carriers
 * that Jackson can deserialize with @JsonProperty or matching field names.
 */
@Service
@Slf4j
public class AiServiceClient {

    private final WebClient webClient;

    public AiServiceClient(@Qualifier("aiWebClient") WebClient webClient) {
        this.webClient = webClient;
    }

    // =========================================================================
    // Response records — mirror the Python FastAPI response models
    // =========================================================================

    public record StoryResult(
            String story_text,
            String model_used,
            Integer token_count
    ) {}

    public record VideoJobResult(
            String job_id,
            String status,
            String video_url,
            String message
    ) {}

    // =========================================================================
    // API calls
    // =========================================================================

    /**
     * Calls POST /api/v1/generate/story on the Python AI service.
     * Blocks until the story is generated (or timeout is reached).
     *
     * @param prompt  Sanitized user prompt (already validated by Spring Boot)
     * @param genre   One of the allowlisted genre values
     * @param userId  For audit logging in the Python service
     */
    public StoryResult generateStory(String prompt, String genre, String userId) {
        log.info("Calling AI service to generate story: genre={}, userId={}", genre, userId);

        Map<String, Object> requestBody = Map.of(
                "prompt", prompt,
                "genre", genre,
                "user_id", userId
        );

        try {
            return webClient.post()
                    .uri("/api/v1/generate/story")
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(StoryResult.class)
                    .block();   // Blocking is intentional — we're in an @Async thread

        } catch (WebClientResponseException ex) {
            log.error("AI service returned error {}: {}", ex.getStatusCode(), ex.getResponseBodyAsString());
            throw new RuntimeException("AI service error: " + ex.getMessage(), ex);
        } catch (Exception ex) {
            log.error("Failed to call AI service for story generation: {}", ex.getMessage(), ex);
            throw new RuntimeException("AI service unavailable: " + ex.getMessage(), ex);
        }
    }

    /**
     * Submits a video generation job to the Python AI service.
     * Returns immediately with a job ID — does NOT wait for the video.
     */
    public VideoJobResult submitVideoJob(String prompt, int durationSeconds, String userId) {
        log.info("Submitting video job to AI service: duration={}s, userId={}", durationSeconds, userId);

        Map<String, Object> requestBody = Map.of(
                "prompt", prompt,
                "duration_seconds", durationSeconds,
                "user_id", userId
        );

        try {
            return webClient.post()
                    .uri("/api/v1/generate/video")
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(VideoJobResult.class)
                    .block();

        } catch (WebClientResponseException ex) {
            log.error("AI service returned error {}: {}", ex.getStatusCode(), ex.getResponseBodyAsString());
            throw new RuntimeException("AI service error: " + ex.getMessage(), ex);
        } catch (Exception ex) {
            log.error("Failed to submit video job: {}", ex.getMessage(), ex);
            throw new RuntimeException("AI service unavailable: " + ex.getMessage(), ex);
        }
    }

    /**
     * Polls the Python AI service for the current status of a video generation job.
     * Returns null if the job was not found (404).
     */
    public VideoJobResult getVideoJobStatus(String jobId) {
        try {
            return webClient.get()
                    .uri("/api/v1/generate/video/status/{jobId}", jobId)
                    .retrieve()
                    .bodyToMono(VideoJobResult.class)
                    .block();

        } catch (WebClientResponseException ex) {
            if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
                log.warn("Video job {} not found in AI service", jobId);
                return null;
            }
            log.error("AI service error polling job {}: {}", jobId, ex.getMessage());
            throw new RuntimeException("AI service error: " + ex.getMessage(), ex);
        } catch (Exception ex) {
            log.error("Failed to poll video job status for {}: {}", jobId, ex.getMessage(), ex);
            throw new RuntimeException("AI service unavailable: " + ex.getMessage(), ex);
        }
    }
}
