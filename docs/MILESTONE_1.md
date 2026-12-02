# Milestone 1: compatibility and rollback strategy

Written **before** the auth and database changes, as requested. Status of every claim is in `docs/TESTING.md`.

## 1. Authentication change

### Design
| Item | Before | After |
|---|---|---|
| Access token | 24 h JWT in an HttpOnly cookie (`vs_session`) and also in the JSON body | **15 min** JWT, returned in JSON, held **in browser memory only** (never in any browser storage) |
| Refresh | none | opaque 256-bit random **refresh token**, stored **hashed (SHA-256)** server-side, **rotated on every use**, reuse of a rotated token revokes the whole token family |
| Revocation | impossible before expiry | per-user `token_version` embedded in the access token (`tv` claim); bumping it invalidates every access token at once. Refresh tokens are individually revocable. |
| Persistence across reload | cookie | **Session 9 change:** the rotating refresh token is kept in `sessionStorage` (per tab, cleared when the tab closes); a reload silently exchanges it for a new access token. Originally none: a reload required signing in again |

### Why no refresh cookie
The planned frontend (`*.github.io`) and any free backend host are different *sites*. A refresh cookie would be a third-party cookie, which Safari/Firefox block and Chrome is restricting. Making it work would need `SameSite=None`, which weakens CSRF posture. The original decision was re-login after reload. In session 9 the project owner asked for sessions to survive a reload, so the refresh token (never the access token) is now also written to `sessionStorage`. It keeps a tab signed in across reloads and disappears when the tab closes; tabs do not share it, so they cannot race to rotate the same token.

### Residual risk (honest)
An XSS bug could read the in-memory access token or the `sessionStorage` refresh token just as it could use the old cookie. Rotation, short access lifetime, reuse detection and `token_version` limit what a stolen token is worth, but they do not remove XSS. React escapes output by default and the app uses no `dangerouslySetInnerHTML`, but no CSP is deployed yet (GitHub Pages cannot set headers; a `<meta>` CSP is a Milestone 2 item).

### Backward compatibility
- **Request format:** `Authorization: Bearer <jwt>` is unchanged, so Postman/curl clients keep working.
- **Login/register response:** the existing `token`, `tokenType`, `user` fields are kept. New fields: `refreshToken`, `expiresInSeconds`. Existing clients that ignore them still work, but their token now lasts 15 min (configurable with `JWT_EXPIRATION_MS`).
- **Tokens issued before the upgrade** (no `tv` claim) stay valid until their own expiry (max 24 h) while `AUTH_ACCEPT_LEGACY_TOKENS=true` (default) **and** the user's `token_version` is still 0. Set it to `false` after 24 h to close the window. A forced "log out everywhere" (`token_version` bump) kills legacy tokens immediately.
- **Cookie mode kept behind a flag** (`AUTH_COOKIE_ENABLED=false` by default). Setting it to `true` restores issuing and reading `vs_session`, which is what the *old* frontend needs.

### Rollback
1. **Fast (config only):** set `AUTH_COOKIE_ENABLED=true`, `AUTH_ACCEPT_LEGACY_TOKENS=true`, `JWT_EXPIRATION_MS=86400000`, redeploy the **old web build**. The old frontend works against the new backend, because no endpoint it uses was removed or renamed.
2. **Full:** redeploy the previous backend image/commit. The additive columns/tables (section 2) are ignored by old code, so no data rollback is needed.
3. No user passwords, accounts, posts or uploads are touched by this change.

## 2. Database change

### What I inspected
Real entity mappings (see `docs/DATABASE.md`): `users, posts, post_likes, comments, follows, stories, user_blocks, reports`. They are created today by Hibernate `ddl-auto=update`; **there is no `V1` baseline and I did not invent one.** The true production schema can only be captured from your live database.

### Strategy: additive only
All Milestone 1 changes are **additive**: new nullable/defaulted columns and new tables. Nothing is dropped, renamed, retyped or backfilled destructively.

| Change | Type | Default for existing rows |
|---|---|---|
| `users.user_role` | new column | `'CONTRIBUTOR'` (every existing user keeps full current abilities) |
| `users.token_version` | new column | `0` |
| `reports.reviewed_by`, `reviewed_at`, `resolution`, `resolution_note` | new nullable columns | `NULL` |
| `refresh_tokens`, `audit_log`, `uploads` | new tables | empty |

### Apply path
- **Local dev:** `ddl-auto=update` creates the same objects (columns carry `@ColumnDefault`, so `NOT NULL` adds succeed on non-empty tables).
- **Production:** profile `prod` sets `ddl-auto=validate`. Apply `backend/db/postgres/001_milestone1_additive.sql` **first** (idempotent: `IF NOT EXISTS`), then start the new app. If the script was skipped, `validate` refuses to start instead of silently changing the schema.
- **Before applying in production:** `pg_dump -Fc` (see `docs/BACKUP_RESTORE.md`) and restore it into a scratch database to prove the dump is usable.

### Rollback
`backend/db/postgres/001_milestone1_rollback.sql` drops only the objects above. Rolling back loses nothing that existed before the milestone. It loses only new data (roles, refresh tokens, audit rows, moderation resolutions).

### Flyway (deferred on purpose)
Flyway needs a truthful `V1`. Procedure once you provide a schema dump:
1. `pg_dump --schema-only --no-owner` from the live DB, taken **before** applying `001`.
2. Save as `V1__baseline.sql`; set `spring.flyway.baseline-version=1`, `baseline-on-migrate=true` so the live DB is *marked* at V1 without re-running it.
3. Convert `001_milestone1_additive.sql` to `V2__milestone1_additive.sql` (already idempotent).
4. Verify on a restored copy, then on production.

### Not executed
No PostgreSQL is available in this environment, so **the SQL has not been run**. It must be applied to a restored copy of your data before production.

## 3. Order of deployment
1. Backup + restore test. 2. Apply `001` SQL. 3. Deploy new backend with `BOOTSTRAP_OWNER_EMAIL` set. 4. Deploy new frontend. 5. After 24 h, set `AUTH_ACCEPT_LEGACY_TOKENS=false`.
