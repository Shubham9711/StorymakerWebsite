package com.storymaker.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Story entity — represents one AI-generated story belonging to a user.
 *
 * Design decisions:
 *
 * 1. ManyToOne to User with LAZY loading.
 *    We almost never need the full User when querying stories. LAZY means
 *    no JOIN is issued unless story.getUser() is explicitly called.
 *    FetchType.EAGER on collections is a common performance antipattern.
 *
 * 2. story_text is TEXT (not VARCHAR).
 *    Stories can be thousands of characters. PostgreSQL TEXT has no length limit
 *    and is stored out-of-line for large values (TOAST storage). Using VARCHAR(255)
 *    here would truncate content silently.
 *
 * 3. No @Version (optimistic locking) — not needed here because stories are
 *    written once (creation) and updated only by our own async background job.
 *    No concurrent user edits are possible in this domain.
 *
 * 4. errorMessage is nullable — only populated when status = FAILED.
 *    It stores a user-friendly message, never a raw Java exception.
 */
@Entity
@Table(name = "stories", indexes = {
    @Index(name = "idx_stories_user_id", columnList = "user_id"),
    @Index(name = "idx_stories_status",  columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Story {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    /**
     * The owning user. LAZY loaded — most story queries don't need the full user.
     * ON DELETE CASCADE is handled by the FK constraint in the Flyway migration (V2).
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** Optional display title — can be auto-generated from the prompt's first sentence. */
    @Column(length = 255)
    private String title;

    /** The user's original prompt text. Stored for display in history and re-generation. */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String prompt;

    @Column(nullable = false, length = 50)
    @Builder.Default
    private String genre = "general";

    /**
     * The AI-generated story content. NULL until status = COMPLETED.
     * columnDefinition = "TEXT" maps to PostgreSQL TEXT type (no length limit).
     */
    @Column(columnDefinition = "TEXT")
    private String storyText;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private GenerationStatus status = GenerationStatus.PENDING;

    /** Which AI model produced this story — useful for debugging and analytics. */
    @Column(length = 100)
    private String modelUsed;

    /** Token count from the LLM response — for cost tracking. */
    private Integer tokenCount;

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
