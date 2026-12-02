# Database (PostgreSQL)

PostgreSQL is the actual database (`pom.xml` has the PostgreSQL driver; `application.properties` uses `jdbc:postgresql`). Earlier docs saying MySQL were wrong and have been corrected. The old `migration-v2-comments-indexes.sql` was MySQL-only (it cannot run on PostgreSQL) and is kept as `LEGACY-MYSQL-…sql.txt`.

## Schema inventory (from the entity mappings, not from a live database)
Tables are currently created by Hibernate (`ddl-auto=update`). Column names use Spring's snake_case naming. **This list is derived from source; verify against `pg_dump --schema-only` of your real database.**

| Table | Key columns | Notes |
|---|---|---|
| `users` | `id` PK, `username` UQ(30), `email` UQ(254), `password_hash`(100), `display_name`(80), `bio`(300), `avatar_url`(2048), `is_private`, `is_active`, `created_at`, **`user_role`**(20), **`token_version`** | last two are Milestone 1 |
| `posts` | `id`, `user_id`→users, `caption`(2200), `media_url`(2048), `media_type`(10), `visibility`(20: PUBLIC/FOLLOWERS), `created_at` | + index `idx_posts_media_url` (M1) |
| `post_likes` | PK (`user_id`,`post_id`), `created_at` | |
| `comments` | `id`, `post_id`, `parent_id`, `user_id`→users, `body`(1000), `created_at` | indexes on (post_id,created_at), parent_id |
| `follows` | PK (`follower_id`,`followed_id`), `created_at` | |
| `stories` | `id`, `user_id`→users, `caption`(500), `media_url`(2048), `created_at`, `expires_at` | + index `idx_stories_media_url` (M1) |
| `user_blocks` | PK (`blocker_id`,`blocked_id`), `created_at` | now enforced across the API |
| `reports` | `id`, `reporter_id`→users, `target_type`(20), `target_id`, `reason`(100), `details`(1000), `status`(20), `created_at`, **`reviewed_by`, `reviewed_at`, `resolution`, `resolution_note`** | last four are M1 |
| **`refresh_tokens`** (M1) | `id`, `user_id`, `token_hash` UQ(64), `family_id`, `family_started_at`, `created_at`, `expires_at`, `revoked_at` | only SHA-256 of the token is stored |
| **`audit_log`** (M1) | `id`, `actor_id`, `action`, `target_type`, `target_id`, `detail`(500), `created_at` | append-only |
| **`uploads`** (M1) | `id` (file name) PK, `owner_id`, `created_at` | upload ownership |

Foreign keys: `posts.user_id`, `comments.user_id`, `stories.user_id`, `reports.reporter_id` are real FKs (JPA `@ManyToOne`). `post_likes`, `follows`, `user_blocks`, `comments.post_id` are plain id columns **without FKs** (existing design; adding FKs needs a data check first and is not done here). `refresh_tokens.user_id` has an FK with `ON DELETE CASCADE` only in the SQL script (the JPA entity maps a plain id).

**Update:** `000_baseline_core.sql` now exists and was executed on PostgreSQL 16 (fresh install + rerun OK).

## Migration policy
- Production: `SPRING_PROFILES_ACTIVE=prod` → `ddl-auto=validate` (never auto-change schema).
- Changes are **additive and idempotent** SQL in `backend/db/postgres/NNN_*.sql` with a matching `*_rollback.sql`.
- Flyway is deliberately **not** adopted yet: a Flyway `V1` must be the *real* schema. Procedure in `docs/MILESTONE_1.md` section 2.
- Never run a script on production before: backup (`docs/BACKUP_RESTORE.md`) → restore into scratch → run there → run the app against it.

## Milestone 1 migration
`backend/db/postgres/001_milestone1_additive.sql` (and `001_milestone1_rollback.sql`). **Not yet executed anywhere.**
