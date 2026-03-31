package com.storymaker.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Video entity — represents one AI-generated video generation job.
 *
 * Key difference from Story: video generation is a multi-step async process.
 * When we call the Python service, it returns a job_id immediately (not the video).
 * We store that job_id and poll for completion.
 *
 * The status field mirrors the Python AI service's job statuses:
 *   PENDING    → just created in our DB
 *   PROCESSING → request sent, Python service acknowledged
 *   COMPLETED  → videoUrl is populated, ready to stream
 *   FAILED     → errorMessage explains why
 *
 * Why store videoUrl in the DB?
 * The URL (or file path) must survive service restarts. Keeping it only in the
 * Python service's in-memory job store would lose it on restart. The Spring Boot
 * DB is the durable record.
 */
@Entity
@Table(name = "videos", indexes = {
    @Index(name = "idx_videos_user_id",   columnList = "user_id"),
    @Index(name = "idx_videos_ai_job_id", columnList = "ai_job_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Video {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /**
     * Optional link to a parent story. A user can generate a video directly from
     * a previously generated story. ON DELETE SET NULL so deleting the story
     * doesn't cascade-delete the video.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "story_id")
    private Story story;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String prompt;

    @Column(nullable = false)
    @Builder.Default
    private Integer durationSecs = 4;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private GenerationStatus status = GenerationStatus.PENDING;

    /**
     * The job ID returned by the Python AI service.
     * Used to poll for completion via GET /api/v1/generate/video/status/{aiJobId}.
     * NULL until the request is sent to the AI service.
     */
    @Column(length = 100)
    private String aiJobId;

    /**
     * URL or path to the generated video file.
     * Populated when status = COMPLETED.
     * In production this would be an S3/GCS URL.
     */
    @Column(length = 500)
    private String videoUrl;

    /** User-facing error message. Only set when status = FAILED. */
    @Column(columnDefinition = "TEXT")
    private String errorMessage;

    @Column(nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
