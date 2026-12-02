# Deployment (free-first). Status: NOTHING DEPLOYED, NOTHING VERIFIED

No public URL is live. The authoring environment had no internet access, so **no hosting provider could be checked**. The statements below are general knowledge, not verified facts. Free tiers change often: check each provider's current terms, limits, region capacity, idle/suspension rules, backup features and payment-method requirements before relying on them.

## Frontend: GitHub Pages (static only)
- Workflow `.github/workflows/pages.yml` (manual `workflow_dispatch`). Needs the repository variable `VITE_API_URL` (HTTPS, ending in `/api`) and Pages enabled with source "GitHub Actions".
- Builds with `VITE_BASE_PATH=/VibeSphere-Web-Final/`, router `basename` from Vite's `BASE_URL`, and copies `index.html` to `404.html` so deep links work after refresh.
- The workflow **refuses to deploy** without `VITE_API_URL`. Target URL (unverified): `https://srivarshan3005-oss.github.io/VibeSphere-Web-Final/`.
- Add the Pages **origin** `https://srivarshan3005-oss.github.io` to the backend's `CORS_ALLOWED_ORIGINS`.

## Backend: still to be chosen (needs Spring Boot + PostgreSQL + persistent disk + HTTPS)
GitHub Pages cannot run it. Candidates to **verify** (my recollection, may be outdated):

| Option | Why it might fit | What to verify |
|---|---|---|
| Oracle Cloud Always Free VM | persistent VM, can run Docker Compose | whether your region has capacity; card required for sign-up; idle-instance reclamation rules; HTTPS needs a domain or tunnel |
| Free managed Postgres (e.g. Neon, Supabase) + free app host | separate DB | pause/expiry of idle or free databases; connection limits; app host sleep/cold starts; **uploads need persistent storage the app host may not give** |
| Self-host (home server/VPS you own) + Cloudflare Tunnel or similar | full control | depends on your machine being online, which contradicts the "independent of my laptop" goal unless it is a dedicated always-on box |

If no provider gives persistent, free, always-on capacity, the honest options are reduced availability (sleep/cold start) or paying/self-hosting. Nothing paid will be enabled without your approval.

## Portable Docker
`docker-compose.yml` (db + api, volumes for data and uploads, health check, `prod` profile). **Untested.** First run on an empty database: set `DDL_AUTO=update` once, then back to `validate`. Existing database: apply `backend/db/postgres/001_milestone1_additive.sql` first. HTTPS must be terminated by a reverse proxy or tunnel in front of port 8080; then set `FORWARD_HEADERS_STRATEGY=framework` only if that proxy is trusted.

## Order of operations
See `docs/MILESTONE_1.md` section 3. Verification checklist once deployed: external browser load, SPA refresh on a deep link, login/refresh/logout round trip across origins, CORS, restart persistence, backup+restore, `/api/health`.
