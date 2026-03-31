-- =============================================================================
-- V2: Create stories and videos tables
-- =============================================================================

CREATE TABLE IF NOT EXISTS stories (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title           VARCHAR(255),
    prompt          TEXT        NOT NULL,
    genre           VARCHAR(50) NOT NULL DEFAULT 'general',
    story_text      TEXT,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    model_used      VARCHAR(100),
    token_count     INT,
    created_at      TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP   NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_story_status
        CHECK (status IN ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_stories_user_id ON stories(user_id);
CREATE INDEX IF NOT EXISTS idx_stories_status  ON stories(status);


CREATE TABLE IF NOT EXISTS videos (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    story_id        UUID        REFERENCES stories(id) ON DELETE SET NULL,
    prompt          TEXT        NOT NULL,
    duration_secs   INT         NOT NULL DEFAULT 4,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    ai_job_id       VARCHAR(100),       -- ID returned by the Python AI service
    video_url       VARCHAR(500),       -- Path/URL to the generated video file
    error_message   TEXT,
    created_at      TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP   NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_video_status
        CHECK (status IN ('PENDING', 'QUEUED', 'PROCESSING', 'COMPLETED', 'FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_videos_user_id ON videos(user_id);
CREATE INDEX IF NOT EXISTS idx_videos_ai_job_id ON videos(ai_job_id);

-- Trigger to auto-update 'updated_at' on any row change
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_stories_updated_at
    BEFORE UPDATE ON stories
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER trg_videos_updated_at
    BEFORE UPDATE ON videos
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();
