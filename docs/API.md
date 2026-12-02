# API examples

Base URL: `http://localhost:8080/api`

## Register
`POST /auth/register`
```json
{"username":"varshan","displayName":"Varshan","email":"varshan@example.com","password":"StrongPass123!"}
```

## Login
`POST /auth/login`
```json
{"email":"varshan@example.com","password":"StrongPass123!"}
```
Returns `{ "token": "...", "tokenType": "Bearer", "user": {...} }`.

For protected endpoints add:
`Authorization: Bearer YOUR_TOKEN`

## Create a post
`POST /posts`
```json
{"caption":"First VibeSphere post ✨","mediaUrl":"https://example.com/photo.jpg","mediaType":"IMAGE","visibility":"PUBLIC"}
```

## Create a story
`POST /stories`
```json
{"caption":"24-hour moment","mediaUrl":"https://example.com/story.jpg"}
```

## Report content
`POST /safety/reports`
```json
{"targetType":"POST","targetId":1,"reason":"SPAM","details":"Repeated promotional spam"}
```

---
# v2 additions (all except `GET /posts` and `GET /uploads/**` need `Authorization: Bearer <token>`)

Errors everywhere: `{"timestamp","status","error","message","fieldErrors":{}}`. Missing/expired token → **401**. Not your resource → **403**.

| Method & path | Notes |
|---|---|
| `GET /posts?page=0&size=10` | Public feed, newest first. `size` max 50 (default 50 = old behaviour). Returns a JSON array; items now include `avatarUrl`, `commentsCount`. |
| `PATCH /posts/{id}` `{"caption"}` | Owner only. |
| `DELETE /posts/{id}` | Owner only; removes its likes and comments. |
| `GET /posts/{id}/comments?page&size` | Oldest first. |
| `POST /posts/{id}/comments` `{"body","parentId"?}` | One reply level (replies to replies attach to the top comment). |
| `DELETE /posts/{id}/comments/{cid}` | Comment author or post owner. |
| `POST /uploads` multipart field `file` | JPEG/PNG/WebP only (checked by file signature), ≤ 5 MB. → `{"url":"/api/uploads/<uuid>.jpg"}`. Use that url as `mediaUrl` / `avatarUrl`. |
| `GET /users/{id}` | Profile + real `postsCount/followersCount/followingCount/followedByMe/isMe`. **No email.** |
| `GET /users/{id}/posts?page&size` | Others see PUBLIC posts only. |
| `GET /users/search?q=` | `q` ≥ 2 chars; returns users **without email**. |
| `PUT /users/me` | Partial: `displayName`(1–80), `bio`(≤300), `avatarUrl`(http(s) or uploaded). |

Breaking-ish changes from v1: `GET /users/{id}` and `/users/search` no longer return `email`; `mediaUrl` must be `http(s)://…` or an uploaded `/api/uploads/…` path; `JWT_SECRET` is mandatory.
Not implemented (no backend support): notifications, direct messages, password reset.

## Visibility and error rules (added in the final pass)
- Like / list comments / add comment on a post: allowed for PUBLIC posts, the author, and followers of the author; otherwise **404** (existence is not revealed).
- A non-numeric id or query value (e.g. `/users/abc`) returns **400**, never 500.

---
# Authentication (Milestone 1: bearer tokens + refresh rotation)
`token` in login/register responses is now a **15-minute access token**. Send it as `Authorization: Bearer <token>`.

| Method & path | Notes |
|---|---|
| `POST /auth/register`, `POST /auth/login` | Response: `{token, tokenType:"Bearer", user, refreshToken, expiresInSeconds}`. `user` now includes `role`. Login is rate limited (5 attempts per account+IP and 30 per IP per 15 min) and register (10 per IP per hour); over the limit: **429** with `Retry-After`. |
| `POST /auth/refresh` `{refreshToken}` | Returns a new `token` **and** a new `refreshToken`. The old refresh token stops working. Replaying an already-used one revokes the whole session and returns 401. 60 per IP per minute. |
| `POST /auth/logout` `{refreshToken?}` | Revokes that session. Always `200 {"loggedOut":true}`. |
| `POST /auth/logout-all` (auth) | Invalidates every access and refresh token of the caller. |

Cookie sessions (`vs_session`) are **off by default**; `AUTH_COOKIE_ENABLED=true` re-enables them only as a rollback path for the old web client (see `docs/MILESTONE_1.md`).

# Roles and permissions
`VIEWER` is read-only (may still like, follow, report). Creating posts, stories, comments and uploads needs `CONTRIBUTOR` or higher. Existing users were migrated to `CONTRIBUTOR`.

| Method & path | Role | Notes |
|---|---|---|
| `GET /moderation/reports?status=OPEN\|RESOLVED\|DISMISSED&page&size` | MODERATOR+ | Oldest first. |
| `GET /moderation/reports/{id}` | MODERATOR+ | |
| `POST /moderation/reports/{id}/resolve` `{decision, note?}` | MODERATOR+ | `decision`: `DISMISS`, `REMOVE_CONTENT` (post/comment), `DEACTIVATE_USER` (user report; target must be below your role; revokes their sessions). A resolved report cannot be resolved twice (409). Audited. |
| `PUT /admin/users/{id}/role` `{role}` | ADMIN+ | Only OWNER may grant/change roles at or above ADMIN. Cannot change your own role or demote the last owner. Audited. |
| `POST /admin/users/{id}/revoke-sessions` | ADMIN+ | Forces re-login everywhere. Audited. |
| `GET /admin/audit?page&size` | ADMIN+ | Newest first. |

# Reports, blocks, uploads
- `POST /safety/reports`: the target must exist (404), you cannot report yourself (400), an identical open report is rejected (409). `MESSAGE` is rejected (400) because messages do not exist.
- `POST /safety/blocks/{userId}` toggles a block **and removes follows in both directions**. A block hides each person from the other in the feed, comments, stories, search, profiles, follows, likes and comments (404, never 403).
- `GET /uploads/{name}`: public if the file is used by a PUBLIC post, an avatar or an active story. Otherwise a bearer token is required and only the uploader, the post author or a (non-blocked) follower may read it; everyone else gets 404. Non-public responses are `Cache-Control: no-store`.

# CORS
`CORS_ALLOWED_ORIGINS` is an explicit allow-list (origins only, no paths). Credentials mode is off unless cookie rollback mode is on.
