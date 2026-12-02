# Security model (Milestone 1)

Status of every control below is **implemented in source, not yet tested end to end** (see `docs/TESTING.md`).

| Area | Control | Where |
|---|---|---|
| Passwords | BCrypt | `SecurityConfig` |
| Sessions | 15-min bearer access token (`tv` version claim) + rotating opaque refresh token (hashed at rest, 7-day sliding, 30-day absolute) | `JwtService`, `RefreshTokenService` |
| Revocation | refresh family revoke on logout/reuse; `token_version` bump on logout-all, admin revoke, deactivation | `SessionService` |
| Brute force | login 5/account+IP and 30/IP per 15 min; register 10/IP/h; refresh 60/IP/min; 429 + `Retry-After` | `RateLimiter`, `AuthController` |
| RBAC | `VIEWER<CONTRIBUTOR<RESEARCHER<MODERATOR<ADMIN<OWNER`; URL rules + service-layer re-checks; roles read from DB every request, so changes apply immediately | `Role`, `SecurityConfig`, `RoleService` |
| Owner bootstrap | `BOOTSTRAP_OWNER_EMAIL` only, no default; only while no owner exists | `RoleService` |
| Role changes | OWNER only above ADMIN; no self-change; last owner protected; audited | `RoleService` |
| CSRF | not applicable to bearer-header auth (no ambient credentials); cookie rollback mode keeps the `X-Requested-With` check | `JwtAuthFilter` |
| CORS | explicit origin allow-list, no `*`, credentials off unless rollback mode | `SecurityConfig` |
| Token leakage | web client attaches the token only to our API origin, never third-party URLs | `web/src/lib/api.ts` |
| Private uploads | non-public files need auth + access (uploader, post author, non-blocked follower); 404 otherwise; `no-store` | `UploadController`, `UploadAccess` |
| Blocks | two-way hiding in feed/comments/stories/search/profile/follow/like; follows removed on block | `BlockService` |
| Moderation | report validation, queue, resolve (dismiss/remove/deactivate), rank checks, audit | `ModerationService` |
| Audit | `audit_log`, `GET /admin/audit` | `AuditService` |
| Errors | one JSON error shape; no stack traces | `ApiExceptionHandler` |

## Not done (see `docs/KNOWN_LIMITATIONS.md`)
CSP, security headers on the static host, MFA, password reset/email verification, per-IP limits shared across replicas, upload re-encoding/virus scanning, dependency scan in CI beyond `npm audit` (backend dependency scanning and secret scanning are still to add), account export/deletion, data-retention controls, AI-related defences (no AI features exist yet).

## Reporting a vulnerability
Open a private GitHub security advisory on the repository. Do not post exploits in public issues.
