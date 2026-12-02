-- Rolls back 001_milestone1_additive.sql. Loses ONLY data created by Milestone 1 (roles, token versions,
-- refresh tokens, audit rows, moderation outcomes, upload ownership). Pre-existing data is untouched.
-- Deploy the previous application version FIRST, then run this. NOT EXECUTED during authoring.
BEGIN;
DROP INDEX IF EXISTS idx_users_avatar_url;
DROP INDEX IF EXISTS idx_stories_media_url;
DROP INDEX IF EXISTS idx_posts_media_url;
DROP TABLE IF EXISTS uploads;
DROP TABLE IF EXISTS audit_log;
DROP TABLE IF EXISTS refresh_tokens;
ALTER TABLE reports DROP COLUMN IF EXISTS resolution_note;
ALTER TABLE reports DROP COLUMN IF EXISTS resolution;
ALTER TABLE reports DROP COLUMN IF EXISTS reviewed_at;
ALTER TABLE reports DROP COLUMN IF EXISTS reviewed_by;
ALTER TABLE users DROP COLUMN IF EXISTS token_version;
ALTER TABLE users DROP COLUMN IF EXISTS user_role;
COMMIT;
