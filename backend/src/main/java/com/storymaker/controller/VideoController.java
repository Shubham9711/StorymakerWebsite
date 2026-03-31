package com.storymaker.controller;

import com.storymaker.dto.VideoGenerateRequest;
import com.storymaker.dto.VideoResponse;
import com.storymaker.entity.User;
import com.storymaker.service.VideoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Video REST controller. Mirrors the StoryController pattern.
 *
 * All endpoints return 202 Accepted for generation requests because
 * video generation is always asynchronous — even in dummy mode, the video
 * is "generating" in a background task.
 */
@RestController
@RequestMapping("/api/v1/videos")
@RequiredArgsConstructor
@Tag(name = "Videos", description = "AI video generation and management")
@SecurityRequirement(name = "bearerAuth")
public class VideoController {

    private final VideoService videoService;

    @PostMapping("/generate")
    @Operation(
        summary = "Generate a video",
        description = "Submits a video generation job. Returns immediately with status=PROCESSING. Poll the ID for completion."
    )
    public ResponseEntity<VideoResponse> generateVideo(
            @Valid @RequestBody VideoGenerateRequest request,
            @AuthenticationPrincipal User currentUser
    ) {
        VideoResponse response = videoService.initiateGeneration(request, currentUser.getId());
        return ResponseEntity.accepted().body(response);
    }

    @GetMapping
    @Operation(summary = "List my videos")
    public ResponseEntity<Page<VideoResponse>> getMyVideos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal User currentUser
    ) {
        int cappedSize = Math.min(size, 50);
        Page<VideoResponse> videos = videoService.getUserVideos(
                currentUser.getId(), PageRequest.of(page, cappedSize)
        );
        return ResponseEntity.ok(videos);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get video by ID — use for polling job status")
    public ResponseEntity<VideoResponse> getVideo(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser
    ) {
        VideoResponse video = videoService.getVideo(id, currentUser.getId());
        return ResponseEntity.ok(video);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a video")
    public ResponseEntity<Void> deleteVideo(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser
    ) {
        videoService.deleteVideo(id, currentUser.getId());
        return ResponseEntity.noContent().build();
    }
}
