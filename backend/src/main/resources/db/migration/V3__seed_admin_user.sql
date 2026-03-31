-- =============================================================================
-- V3: Seed the default admin account
-- =============================================================================
-- This creates a bootstrapping admin account on first deploy.
-- The password hash below is BCrypt(12) of the string: Admin@StoryMaker1
--
-- IMPORTANT: Change this password immediately after first login.
-- In production, inject the hash via an environment variable or secrets manager
-- rather than storing it in version control.
--
-- To generate a new hash (Spring Boot CLI):
--   spring encodepassword 'YourNewPassword'
-- Or with Python:
--   python -c "import bcrypt; print(bcrypt.hashpw(b'YourPass', bcrypt.gensalt(12)).decode())"
--
-- ON CONFLICT DO NOTHING: safe to re-run on existing deployments — idempotent.
-- =============================================================================

INSERT INTO users (id, username, email, password, role, enabled, created_at, updated_at)
VALUES (
    gen_random_uuid(),
    'admin',
    'admin@storymaker.local',
    '$2a$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQyCjFi0z2yNsZJoE4jXM.lCe',
    'ROLE_ADMIN',
    true,
    NOW(),
    NOW()
)
ON CONFLICT (email) DO NOTHING;
