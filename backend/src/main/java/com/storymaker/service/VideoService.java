package com.storymaker.service;

import com.storymaker.dto.VideoGenerateRequest;
import com.storymaker.dto.VideoResponse;
import com.storymaker.entity.GenerationStatus;
import com.storymaker.entity.Story;
import com.storymaker.entity.User;
import com.storymaker.entity.Video;
import com.storymaker.exception.ApiException;
import com.storymaker.repository.StoryRepository;
import com.storymaker.repository.UserRepository;
import com.storymaker.repository.VideoRepository;
import com.storymaker.security.InputSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Video Service — orchestrates video generation with a polling-based status model.
 *
 * Video generation is fundamentally different from story generation:
 * - Story: AI service responds synchronously with the generated text (~2-30 seconds).
 * - Video: AI service responds immediately with a job ID. The actual generation
 *   happens in the background (30 seconds to several minutes for real GPU inference).
 *
 * This means we need TWO async patterns:
 *
 * 1. Submit phase (@Async): Send the request to the AI service, store the job ID.
 *    Returns quickly — the AI service acknowledges and gives us a job_id.
 *
 * 2. Poll phase (@Scheduled): Every N seconds, query the AI service for all in-flight
 *    job statuses and update our DB records. Angular polls Spring Boot, Spring Boot
 *    polls the Python service.
 *
 * Why @Scheduled polling (not webhooks)?
 * Webhooks require the Python service to know our Spring Boot callback URL, which
 * adds configuration complexity and creates a callback authentication problem.
 * Polling is simpler, stateless, and works correctly even if either service restarts.
 * At our scale (< 100 concurrent video jobs), polling every 5 seconds is fine.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class VideoService {

    private final VideoRepository videoRepository;
    private final UserRepository userRepository;
    private final StoryRepository storyRepository;
    private final AiServiceClient aiServiceClient;
    private final InputSanitizer inputSanitizer;

    // =========================================================================
    // Public API (called by controller)
    // =========================================================================

    @Transactional
    public VideoResponse initiateGeneration(VideoGenerateRequest request, UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException("User not found.", HttpStatus.NOT_FOUND));

        // Optionally link to a parent story (must belong to same user)
        Story parentStory = null;
        if (request.getStoryId() != null) {
            parentStory = storyRepository.findByIdAndUserId(request.getStoryId(), userId)
                    .orElseThrow(() -> new ApiException(
                            "Story not found or does not belong to you.", HttpStatus.NOT_FOUND
                    ));
        }

        String sanitizedPrompt = inputSanitizer.sanitizePrompt(request.getPrompt());
        if (sanitizedPrompt == null || sanitizedPrompt.isBlank()) {
            throw new ApiException("Prompt contains no valid content after sanitization.", HttpStatus.BAD_REQUEST);
        }

        Video video = Video.builder()
                .user(user)
                .story(parentStory)
                .prompt(sanitizedPrompt)
                .durationSecs(request.getDurationSeconds())
                .status(GenerationStatus.PENDING)
                .build();

        Video saved = videoRepository.save(video);
        log.info("Video {} created for user {} — submitting to AI service", saved.getId(), userId);

        submitVideoJobAsync(saved.getId(), sanitizedPrompt,
                request.getDurationSeconds(), userId.toString());

        return VideoResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public Page<VideoResponse> getUserVideos(UUID userId, Pageable pageable) {
        return videoRepository
                .findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(VideoResponse::from);
    }

    @Transactional(readOnly = true)
    public VideoResponse getVideo(UUID videoId, UUID userId) {
        Video video = videoRepository.findByIdAndUserId(videoId, userId)
                .orElseThrow(() -> new ApiException("Video not found.", HttpStatus.NOT_FOUND));
        return VideoResponse.from(video);
    }

    @Transactional
    public void deleteVideo(UUID videoId, UUID userId) {
        Video video = videoRepository.findByIdAndUserId(videoId, userId)
                .orElseThrow(() -> new ApiException("Video not found.", HttpStatus.NOT_FOUND));
        videoRepository.delete(video);
        log.info("Video {} deleted by user {}", videoId, userId);
    }

    // =========================================================================
    // Async submission
    // =========================================================================

    @Async("aiTaskExecutor")
    @Transactional
    public void submitVideoJobAsync(UUID videoId, String prompt, int durationSecs, String userId) {
        Video video = videoRepository.findById(videoId).orElse(null);
        if (video == null) return;

        try {
            video.setStatus(GenerationStatus.PROCESSING);
            videoRepository.save(video);

            AiServiceClient.VideoJobResult jobResult =
                    aiServiceClient.submitVideoJob(prompt, durationSecs, userId);

            video.setAiJobId(jobResult.job_id());
            // If dummy mode completes instantly, status may already be 'completed'
            updateVideoFromJobResult(video, jobResult);

            log.info("Video {} submitted. AI job ID: {}", videoId, jobResult.job_id());

        } catch (Exception ex) {
            log.error("Failed to submit video job for {}: {}", videoId, ex.getMessage(), ex);
            video.setStatus(GenerationStatus.FAILED);
            video.setErrorMessage("Failed to start video generation. Please try again.");
        } finally {
            videoRepository.save(video);
        }
    }

    // =========================================================================
    // Scheduled status polling
    // =========================================================================

    /**
     * Polls the Python AI service every 5 seconds for all in-flight video jobs.
     *
     * @Scheduled(fixedDelay) means: wait 5s AFTER the previous execution finishes
     * (not a fixed rate). This prevents pile-up if the AI service is slow.
     *
     * Why not @Async here?
     * @Scheduled runs on a single scheduled thread. The polling itself calls
     * aiServiceClient which is already configured with a 120s timeout. We don't
     * want multiple polling threads to overlap — fixedDelay prevents that.
     */
    @Scheduled(fixedDelay = 5_000, initialDelay = 10_000)
    @Transactional
    public void pollVideoJobStatuses() {
        List<Video> inFlightVideos = videoRepository.findByStatusIn(
                List.of(GenerationStatus.PROCESSING)
        );

        if (inFlightVideos.isEmpty()) return;

        log.debug("Polling status for {} in-flight video jobs", inFlightVideos.size());

        for (Video video : inFlightVideos) {
            if (video.getAiJobId() == null) continue;

            try {
                AiServiceClient.VideoJobResult jobResult =
                        aiServiceClient.getVideoJobStatus(video.getAiJobId());

                if (jobResult == null) {
                    log.warn("AI service has no record of job {}. Marking as FAILED.", video.getAiJobId());
                    video.setStatus(GenerationStatus.FAILED);
                    video.setErrorMessage("Video generation job was lost. Please try again.");
                } else {
                    updateVideoFromJobResult(video, jobResult);
                }

                videoRepository.save(video);

            } catch (Exception ex) {
                // Don't mark as FAILED on a transient poll error — retry next cycle
                log.warn("Transient error polling job {}: {}", video.getAiJobId(), ex.getMessage());
            }
        }
    }

    // =========================================================================
    // Private helpers
    // =========================================================================

    /**
     * Maps a Python AI service job result to our Video entity status.
     * Centralises the status string → enum mapping in one place.
     */
    private void updateVideoFromJobResult(Video video, AiServiceClient.VideoJobResult result) {
        switch (result.status().toLowerCase()) {
            case "completed" -> {
                video.setStatus(GenerationStatus.COMPLETED);
                video.setVideoUrl(result.video_url());
            }
            case "failed" -> {
                video.setStatus(GenerationStatus.FAILED);
                video.setErrorMessage("Video generation failed. Please try again.");
            }
            case "queued", "processing" ->
                video.setStatus(GenerationStatus.PROCESSING);
            default ->
                log.warn("Unknown job status '{}' for video {}", result.status(), video.getId());
        }
    }
}
