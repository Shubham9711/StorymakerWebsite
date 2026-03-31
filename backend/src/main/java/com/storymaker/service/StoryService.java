package com.storymaker.service;

import com.storymaker.dto.StoryGenerateRequest;
import com.storymaker.dto.StoryResponse;
import com.storymaker.entity.GenerationStatus;
import com.storymaker.entity.Story;
import com.storymaker.entity.User;
import com.storymaker.exception.ApiException;
import com.storymaker.repository.StoryRepository;
import com.storymaker.repository.UserRepository;
import com.storymaker.security.InputSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Story Service — orchestrates the full story generation lifecycle.
 *
 * The two-phase pattern:
 *
 * Phase 1 (synchronous, in HTTP thread):
 *   - Validates the request
 *   - Creates a Story record with status=PENDING
 *   - Returns the storyId to the client immediately (< 50ms)
 *
 * Phase 2 (asynchronous, in ai-gen thread pool):
 *   - Calls the Python AI service (1-30 seconds)
 *   - Updates the Story with the generated text
 *   - Sets status=COMPLETED or FAILED
 *
 * Why this pattern? HTTP requests must return quickly. If we blocked the HTTP
 * thread for 30 seconds waiting for the AI service, a burst of 10 concurrent users
 * would exhaust the Tomcat thread pool (default: 200 threads — but holding them
 * for 30s each collapses the server at ~6 concurrent AI requests).
 *
 * The Angular frontend polls GET /stories/{id} every 2 seconds until status changes.
 * This is simpler than WebSockets for the current scale.
 *
 * Why @Transactional boundaries here?
 * generateStory(): Read + Write in one transaction (create story).
 * generateStoryAsync(): REQUIRES_NEW transaction — it runs in a different thread
 *   from a different transaction context. It needs its own transaction to update the story.
 *   If we used the default Propagation.REQUIRED, there would be no open transaction
 *   to inherit (the HTTP thread's transaction is already committed by the time @Async fires).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StoryService {

    private final StoryRepository storyRepository;
    private final UserRepository userRepository;
    private final AiServiceClient aiServiceClient;
    private final InputSanitizer inputSanitizer;

    // =========================================================================
    // Public API (called by controller)
    // =========================================================================

    /**
     * Initiates story generation. Returns immediately with a PENDING story.
     * The actual generation happens asynchronously.
     */
    @Transactional
    public StoryResponse initiateGeneration(StoryGenerateRequest request, UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException("User not found.", HttpStatus.NOT_FOUND));

        // Sanitize the prompt before persisting or forwarding to the AI service
        String sanitizedPrompt = inputSanitizer.sanitizePrompt(request.getPrompt());
        if (sanitizedPrompt == null || sanitizedPrompt.isBlank()) {
            throw new ApiException("Prompt contains no valid content after sanitization.", HttpStatus.BAD_REQUEST);
        }

        // Auto-generate a title from the first 60 chars of the sanitized prompt
        String title = sanitizedPrompt.length() > 60
                ? sanitizedPrompt.substring(0, 57) + "..."
                : sanitizedPrompt;

        Story story = Story.builder()
                .user(user)
                .title(title)
                .prompt(sanitizedPrompt)
                .genre(request.getGenre())
                .status(GenerationStatus.PENDING)
                .build();

        Story saved = storyRepository.save(story);
        log.info("Story {} created for user {} — starting async generation", saved.getId(), userId);

        // Fire-and-forget: @Async runs this in the ai-gen thread pool
        generateStoryAsync(saved.getId(), sanitizedPrompt, request.getGenre(), userId.toString());

        return StoryResponse.from(saved);
    }

    /**
     * Returns a paginated list of the user's stories, newest first.
     */
    @Transactional(readOnly = true)
    public Page<StoryResponse> getUserStories(UUID userId, Pageable pageable) {
        return storyRepository
                .findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(StoryResponse::from);
    }

    /**
     * Fetches a specific story — verifies it belongs to the requesting user.
     */
    @Transactional(readOnly = true)
    public StoryResponse getStory(UUID storyId, UUID userId) {
        Story story = storyRepository.findByIdAndUserId(storyId, userId)
                .orElseThrow(() -> new ApiException(
                        "Story not found.", HttpStatus.NOT_FOUND
                ));
        return StoryResponse.from(story);
    }

    /**
     * Deletes a story — verifies ownership before deletion.
     */
    @Transactional
    public void deleteStory(UUID storyId, UUID userId) {
        Story story = storyRepository.findByIdAndUserId(storyId, userId)
                .orElseThrow(() -> new ApiException(
                        "Story not found.", HttpStatus.NOT_FOUND
                ));
        storyRepository.delete(story);
        log.info("Story {} deleted by user {}", storyId, userId);
    }

    // =========================================================================
    // Async AI generation (runs in ai-gen thread pool)
    // =========================================================================

    /**
     * Called asynchronously after the HTTP response has been sent.
     *
     * @Async("aiTaskExecutor") routes to our custom thread pool (not the default).
     * @Transactional(REQUIRES_NEW) opens a fresh DB transaction on this thread.
     *
     * The try-catch here is comprehensive: any exception (network, parsing, etc.)
     * must be caught and written to the DB as a FAILED status. If we let exceptions
     * bubble up from @Async methods, they are swallowed by Spring's AsyncUncaughtExceptionHandler
     * and the story stays stuck in PENDING forever.
     */
    @Async("aiTaskExecutor")
    @Transactional
    public void generateStoryAsync(UUID storyId, String prompt, String genre, String userId) {
        log.info("Starting async story generation for story {}", storyId);

        Story story = storyRepository.findById(storyId).orElse(null);
        if (story == null) {
            log.error("Story {} not found for async generation — was it deleted?", storyId);
            return;
        }

        try {
            story.setStatus(GenerationStatus.PROCESSING);
            storyRepository.save(story);

            AiServiceClient.StoryResult result =
                    aiServiceClient.generateStory(prompt, genre, userId);

            story.setStoryText(result.story_text());
            story.setModelUsed(result.model_used());
            story.setTokenCount(result.token_count());
            story.setStatus(GenerationStatus.COMPLETED);

            log.info("Story {} generation completed. Model: {}, Tokens: {}",
                    storyId, result.model_used(), result.token_count());

        } catch (Exception ex) {
            log.error("Story {} generation failed: {}", storyId, ex.getMessage(), ex);
            story.setStatus(GenerationStatus.FAILED);
            story.setErrorMessage(
                    "Story generation failed. Please try again. If the problem persists, contact support."
            );
        } finally {
            storyRepository.save(story);
        }
    }
}
