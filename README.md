# VibeSphere (web)

Browser version of VibeSphere: **React + TypeScript + Vite + React Router + Axios** frontend (`web/`) on the existing **Spring Boot + PostgreSQL** backend (`backend/`). No Expo, no React Native, no Android/iOS folders or tools.

```
VibeSphere/
  web/       React app (npm)            -> http://localhost:5173
  backend/   Spring Boot API (Maven)    -> http://localhost:8080/api
  docs/      API, DATABASE, SECURITY, DEPLOYMENT, TESTING, KNOWN_LIMITATIONS, MILESTONE_1, FEATURE_REGISTRY
```

## Requirements (Windows 11)
- **Node.js 20.19+ or 22+** and npm (`node -v`)
- **JDK 21** and **Maven 3.9+** for the backend
- **PostgreSQL 16** (local install, or Docker Desktop: command below)

## 1. PostgreSQL
```cmd
docker run --name vibesphere-pg -e POSTGRES_PASSWORD=choose-a-password -e POSTGRES_DB=vibesphere_db -p 5432:5432 -d postgres:16
```
Later: `docker start vibesphere-pg`. Without Docker, create an empty database `vibesphere_db` in your own PostgreSQL. On a **fresh local database** the tables are created automatically on first backend start (`ddl-auto=update`, development only). For production use profile `prod` (schema validation only) and the SQL in `backend/db/postgres/`: see `docs/MILESTONE_1.md` and `docs/DATABASE.md`. (The old `migration-v2-comments-indexes.sql` was MySQL-only and has been retired to `*.sql.txt`.)

## 2. Backend (Command Prompt A)
`JWT_SECRET` has no default; the API refuses to start without a random value of at least 32 characters. Generate one in PowerShell:
```powershell
[Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Maximum 256 }) -as [byte[]])
```
Then in **cmd**:
```cmd
cd C:\dev\VibeSphere\backend
set DB_URL=jdbc:postgresql://localhost:5432/vibesphere_db
set DB_USERNAME=postgres
set DB_PASSWORD=choose-a-password
set JWT_SECRET=paste-the-generated-value-here
mvn spring-boot:run
```
Check <http://localhost:8080/api/health>. Uploaded images are stored in `backend\uploads`.

## 3. Web app (Command Prompt B)
```cmd
cd C:\dev\VibeSphere\web
npm.cmd ci
copy .env.example .env
npm.cmd run dev
```
Open **http://localhost:5173** . Register an account and use it. Sessions live in memory only, so **reloading the page signs you out** (by design, see Security model).

`web\.env` only holds `VITE_API_URL` (default `http://localhost:8080/api`). It contains no secrets; JWT secret and database credentials exist only in the backend's environment.

## Scripts (in `web/`)
| Command | What it does |
|---|---|
| `npm.cmd run dev` | Dev server on port 5173 |
| `npm.cmd run typecheck` | TypeScript check |
| `npm.cmd run lint` | ESLint |
| `npm.cmd test` | Vitest |
| `npm.cmd run build` | Type-check + production bundle in `web\dist` |
| `npm.cmd run preview` | Serve the production bundle on port 4173 |
| `npm.cmd run check` | All of the above in order |

## Security model
- **Bearer tokens in memory.** Sign-in returns a 15-minute access token and a rotating refresh token. The web app keeps both in JavaScript memory only (never localStorage/sessionStorage/cookies); a short-lived access token is renewed silently using the refresh token. Reloading the page requires signing in again. Reuse of an already-rotated refresh token revokes that whole session family. `POST /auth/logout-all` and admin "revoke sessions" invalidate every token of a user immediately.
- **Roles** (`VIEWER < CONTRIBUTOR < RESEARCHER < MODERATOR < ADMIN < OWNER`) are enforced by the backend. The first owner comes from the `BOOTSTRAP_OWNER_EMAIL` environment variable.
- **Login/register/refresh rate limits**, **block filtering** (feed, comments, stories, search, profiles, follows), **private upload access** and a **moderation queue** exist as backend features. Details and limits: `docs/SECURITY.md`.
- For cross-site hosting (GitHub Pages + separate API) add the site **origin** to `CORS_ALLOWED_ORIGINS`.
- Compatibility, rollback and the database plan: `docs/MILESTONE_1.md`. What was and was not verified: `docs/TESTING.md`. Gaps: `docs/KNOWN_LIMITATIONS.md`.
