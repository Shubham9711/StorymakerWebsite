package com.storymaker.repository;

import com.storymaker.entity.GenerationStatus;
import com.storymaker.entity.Video;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Video data access layer.
 *
 * findByStatusIn is used by the video polling scheduler: it fetches all videos
 * that are still in-flight (PENDING or PROCESSING) and checks the AI service
 * for their completion status. This replaces individual polling per request
 * with a single efficient batch query.
 */
@Repository
public interface VideoRepository extends JpaRepository<Video, UUID> {

    Page<Video> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    @Query("SELECT v FROM Video v WHERE v.id = :id AND v.user.id = :userId")
    Optional<Video> findByIdAndUserId(UUID id, UUID userId);

    /**
     * Finds all videos awaiting AI generation completion.
     * Used by the VideoPollingScheduler to batch-check job statuses.
     */
    List<Video> findByStatusIn(List<GenerationStatus> statuses);

    /** Used to look up a video by its Python AI service job ID. */
    Optional<Video> findByAiJobId(String aiJobId);

    long countByStatus(GenerationStatus status);

    // =========================================================================
    // Admin queries
    // =========================================================================

    /** Admin: all videos across all users, newest first. */
    Page<Video> findAllByOrderByCreatedAtDesc(Pageable pageable);

    /** Admin: count videos belonging to a specific user. */
    long countByUserId(UUID userId);
}
