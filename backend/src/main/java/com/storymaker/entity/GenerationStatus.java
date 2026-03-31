package com.storymaker.entity;

/**
 * Shared status lifecycle for both Story and Video generation jobs.
 *
 * Why a shared enum (not separate enums per entity)?
 * The status lifecycle is identical for both domains. A shared enum means:
 * - Angular can use a single type for both story and video status displays
 * - Status transitions are defined once (no drift between domains)
 * - The Python AI service uses the same string values in its job responses
 *
 * State machine:
 *   PENDING → PROCESSING → COMPLETED
 *                       ↘ FAILED
 */
public enum GenerationStatus {

    /** Job created in the DB, not yet sent to the AI service. */
    PENDING,

    /** Request sent to the Python AI service, awaiting response. */
    PROCESSING,

    /** AI generation completed successfully. Content is available. */
    COMPLETED,

    /** Generation failed. errorMessage field will contain the reason. */
    FAILED
}
