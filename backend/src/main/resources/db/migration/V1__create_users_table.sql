-- =============================================================================
-- V1: Create users table and roles
-- =============================================================================
-- Using Flyway for schema management means:
--   1. Schema changes are version-controlled alongside code
--   2. Migrations run automatically on startup — zero manual DDL
--   3. Rollbacks are tracked (write V1__..._rollback.sql if needed)
-- =============================================================================

CREATE TABLE IF NOT EXISTS users (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username    VARCHAR(50)  NOT NULL UNIQUE,
    email       VARCHAR(255) NOT NULL UNIQUE,
    password    VARCHAR(255) NOT NULL,   -- BCrypt hash, never plaintext
    role        VARCHAR(20)  NOT NULL DEFAULT 'ROLE_USER',
    enabled     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- Partial index: fast lookups by email (used in auth)
CREATE INDEX IF NOT EXISTS idx_users_email ON users(email);

-- Ensure role values are constrained
ALTER TABLE users
    ADD CONSTRAINT chk_users_role
    CHECK (role IN ('ROLE_USER', 'ROLE_ADMIN'));
