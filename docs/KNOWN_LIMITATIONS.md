# Known limitations (updated for Milestone 1)

## Verification gaps (most important)
- **Nothing in Milestone 1 has been run against a real Spring Boot + PostgreSQL stack or a browser.** The authoring sandbox had no Maven, no Spring jars, no PostgreSQL, no Docker, no npm registry. See `docs/TESTING.md` for exactly what was and was not executed.
- The Java sources were only **syntax-checked** (javac parse). Type/symbol errors are possible until `mvn test` runs. The frontend sources were only **parse-checked**; `tsc`, ESLint and Vitest have not run.
- The new SQL (`backend/db/postgres/*.sql`) has **never been executed**. Run it on a restored copy first.
- The existing tests and the 63 frontend tests claimed by earlier docs were **not re-run**; the frontend tests were edited for the in-memory session and need a real run.

## Authentication
- **Reload = sign in again.** Tokens are memory-only. This is deliberate (see `docs/MILESTONE_1.md`).
- An XSS bug could still read in-memory tokens. No Content-Security-Policy is deployed yet (GitHub Pages cannot send headers; a `<meta>` CSP is future work).
- Rate limits are in memory per server instance (not shared across replicas), use fixed windows (up to 2x burst at a boundary) and key on `request.getRemoteAddr()`. Behind a reverse proxy set `FORWARD_HEADERS_STRATEGY=framework` only if the proxy is trusted, otherwise all users share the proxy's address.
- Two browser tabs refreshing with the same token at the same instant look like token reuse and end that session.
- Login does not equalise timing for unknown emails (user enumeration by timing is possible).
- No password reset, email verification or MFA.

## Authorization / moderation
- Moderation, role administration and the audit log are **API only**: there is no UI yet.
- No appeals workflow, no moderation of stories or users beyond deactivation.
- Audit rows are committed independently (so they survive rollbacks). In a rare commit failure an audited action might not have happened.
- Blocked users' replies are hidden from comment lists, which can orphan replies under a hidden parent comment. Comment counts on posts still include hidden comments.

## Uploads
- Story media is treated as readable by anyone with the URL while the story is active (stories are shown to all members). Only media of non-public posts is protected.
- Uploads are stored on local disk (ephemeral on many free hosts); files are not re-encoded or virus-scanned.
- Files uploaded before Milestone 1 have no owner row; access is derived from the posts that use them. Unreferenced legacy files are readable by nobody.

## Data and deployment
- `ddl-auto=update` is still the default (development). Production must use `SPRING_PROFILES_ACTIVE=prod` plus the SQL scripts. Flyway is not adopted yet because a truthful baseline needs a dump of the real database.
- **No free backend host has been verified.** See `docs/DEPLOYMENT.md`. Without a persistent backend the GitHub Pages site cannot work.
- The Pages workflow is manual and refuses to deploy without `VITE_API_URL`. **No public URL is live.**
- The authoring environment could not check whether `main` on GitHub matches the ZIP.

## Product gaps unchanged
- 225 of 230 planned Possibility Engineering features are PLANNED only. 5 are IN_PROGRESS (backend only). See `docs/FEATURE_REGISTRY.md`.
- The comments page cannot fetch a single post; videos are unsupported; notifications, direct messages and password reset do not exist.
