# Changelog

## Milestone 1 (branch `feature/vibesphere-2-possibility-network`), unreleased, untested end to end
### Security
- Bearer access tokens in memory (15 min) + rotating refresh tokens with reuse detection; `logout-all`; admin session revoke.
- Role model (6 roles) enforced in the backend; owner bootstrap via env var; admin role endpoint; audit log.
- Login/register/refresh rate limiting (429 + Retry-After).
- Private upload access (`GET /uploads/{name}` authorised); upload ownership recorded.
- Block filtering across feed, comments, stories, search, profiles, follows, likes; follows removed on block.
- Moderation workflow: validated reports, moderator queue, resolve/dismiss/remove/deactivate, audited.
### Database
- Additive PostgreSQL SQL + rollback (`backend/db/postgres/001_*`); `prod` profile validates only. MySQL-only script retired.
### Frontend / deployment
- In-memory session store, silent refresh, token only sent to our API, authenticated image loader for non-public posts.
- GitHub Pages readiness (base path, router basename, 404 fallback), CI workflow, manual Pages workflow, docker-compose.
### Docs
- Corrected MySQL → PostgreSQL; new DATABASE, SECURITY, DEPLOYMENT, BACKUP_RESTORE, MILESTONE_1; 230-feature registry (all PLANNED except 5 IN_PROGRESS).
### Breaking behaviour
- Access tokens last 15 min (was 24 h); `/auth/login` and `/auth/register` rate limited; VIEWER role cannot create content; uploads of non-public posts are no longer public; the web app needs sign-in after every reload.
