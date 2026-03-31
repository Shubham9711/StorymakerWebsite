-- =============================================================================
-- V4: Add missing error_message column to stories table
-- =============================================================================
-- The Story entity has an errorMessage field (set when status = FAILED)
-- that was omitted from the V2 migration.

ALTER TABLE stories ADD COLUMN IF NOT EXISTS error_message TEXT;
