package com.storymaker.repository;

import com.storymaker.entity.GenerationStatus;
import com.storymaker.entity.Story;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Story data access layer.
 *
 * Pagination is first-class here: findByUserId returns a Page<Story> so the
 * dashboard can show "my last 10 stories" without loading thousands of records.
 *
 * The @Query for findByIdAndUserId is a critical security control: it ensures
 * a user can ONLY fetch their own story. Without the userId check, any
 * authenticated user could read any story by guessing its UUID.
 * We enforce this at the DB query level (not just the service layer) for defense-in-depth.
 */
@Repository
public interface StoryRepository extends JpaRepository<Story, UUID> {

    /**
     * Returns all stories for a user, newest first, paginated.
     * Used by the dashboard to show the user's story history.
     */
    Page<Story> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    /**
     * Fetches a story ONLY if it belongs to the specified user.
     * This prevents horizontal privilege escalation (user A reading user B's story).
     */
    @Query("SELECT s FROM Story s WHERE s.id = :id AND s.user.id = :userId")
    Optional<Story> findByIdAndUserId(UUID id, UUID userId);

    /** Admin endpoint: count stories by status (for platform analytics). */
    long countByStatus(GenerationStatus status);

    // =========================================================================
    // Admin queries — no user_id filter; admins see everything
    // =========================================================================

    /** Admin: all stories across all users, newest first. */
    Page<Story> findAllByOrderByCreatedAtDesc(Pageable pageable);

    /** Admin: count stories belonging to a specific user. */
    long countByUserId(UUID userId);
}
