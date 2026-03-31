package com.storymaker.controller;

import com.storymaker.dto.StoryGenerateRequest;
import com.storymaker.dto.StoryResponse;
import com.storymaker.entity.User;
import com.storymaker.service.StoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Story REST controller.
 *
 * @AuthenticationPrincipal User: Spring Security injects the authenticated User entity
 * directly from the SecurityContext — no manual token parsing in controllers.
 * This is set up by JwtAuthFilter which stores the full UserDetails in the context.
 *
 * The controller is intentionally thin:
 * - Parse request, validate DTO (@Valid)
 * - Extract authenticated user
 * - Delegate all logic to StoryService
 * - Shape the HTTP response
 *
 * No business logic, no DB calls, no AI calls live here.
 */
@RestController
@RequestMapping("/api/v1/stories")
@RequiredArgsConstructor
@Tag(name = "Stories", description = "AI story generation and management")
@SecurityRequirement(name = "bearerAuth")   // OpenAPI UI: shows lock icon, sends JWT
public class StoryController {

    private final StoryService storyService;

    /**
     * POST /api/v1/stories/generate
     * Initiates story generation. Returns 202 Accepted with a PENDING story.
     *
     * 202 (not 201 Created) is semantically correct: the resource exists in the DB
     * but is not yet complete. The client should poll until status = COMPLETED.
     */
    @PostMapping("/generate")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Generate a story", description = "Starts async story generation. Poll the returned ID for completion.")
    public ResponseEntity<StoryResponse> generateStory(
            @Valid @RequestBody StoryGenerateRequest request,
            @AuthenticationPrincipal User currentUser
    ) {
        StoryResponse response = storyService.initiateGeneration(request, currentUser.getId());
        return ResponseEntity.accepted().body(response);
    }

    /**
     * GET /api/v1/stories?page=0&size=10
     * Returns the authenticated user's story history, paginated.
     */
    @GetMapping
    @Operation(summary = "List my stories", description = "Returns the current user's stories, newest first.")
    public ResponseEntity<Page<StoryResponse>> getMyStories(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal User currentUser
    ) {
        // Cap page size to prevent massive data dumps
        int cappedSize = Math.min(size, 50);
        Pageable pageable = PageRequest.of(page, cappedSize);
        Page<StoryResponse> stories = storyService.getUserStories(currentUser.getId(), pageable);
        return ResponseEntity.ok(stories);
    }

    /**
     * GET /api/v1/stories/{id}
     * Fetches a single story by ID. Used by Angular for polling and direct navigation.
     * Returns 404 if not found OR if the story belongs to a different user.
     */
    @GetMapping("/{id}")
    @Operation(summary = "Get a story by ID")
    public ResponseEntity<StoryResponse> getStory(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser
    ) {
        StoryResponse story = storyService.getStory(id, currentUser.getId());
        return ResponseEntity.ok(story);
    }

    /**
     * DELETE /api/v1/stories/{id}
     * Deletes a story. Only the owner can delete their own story.
     * Returns 204 No Content on success (no body — nothing to return).
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a story")
    public ResponseEntity<Void> deleteStory(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser
    ) {
        storyService.deleteStory(id, currentUser.getId());
        return ResponseEntity.noContent().build();
    }
}
