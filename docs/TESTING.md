# Testing evidence (Milestone 1)

Rule: nothing below is described as passed unless it was executed. "Written" ≠ "run".

## Environment of this authoring session
Linux sandbox, Node 22.23.5, npm (bundled), OpenJDK 21.0.13 **runtime + `jdk.compiler` module only** (no `javac` launcher, no Maven, no JUnit/Spring/Mockito jars), Python 3.12, global TypeScript 6.0.3. **No internet access** (DNS for `registry.npmjs.org` does not resolve), no PostgreSQL, no Docker, no browser.

## Resolving the earlier npm contradiction
My earlier report said `npm ci` "installed 217 packages" and also that installation failed. **The correct statement: `npm ci` FAILED.** `node_modules` contained 217 *empty package directories* left by the aborted run, with `.bin` empty and `typescript`, `vite`, `vitest`, `eslint`, `@types/node` all absent. I mistook the directory count for an install. Evidence: `curl https://registry.npmjs.org/react` → "Could not resolve host"; a second `npm ci` (150 s cap) exited 1 with npm's own "Exit handler never called" error. I deleted the debris before committing.

## What was executed, with exact results
| # | Command / method | Result |
|---|---|---|
| 1 | `npm ci` (web) | **FAILED**: registry unreachable (above) |
| 2 | `npm run typecheck`, `npm run lint`, `npm test`, `npm run build`, `npm audit` | **NOT RUN**: blocked by #1 (dependencies missing). Not code failures. |
| 3 | `mvn test` (backend) | **NOT RUN**: no Maven, no jars, no network |
| 4 | Java: `java -m jdk.compiler/com.sun.tools.javac.Main -proc:none -Xmaxerrs 9999 -d /tmp/jout $(find backend/src -name "*.java")` (58 main + 12 test files) | 1301 diagnostics, **all** "package/symbol does not exist" caused by missing Spring/JPA/JUnit jars; **0 syntax or other errors**. This proves syntax only, **not** that types/imports are correct. |
| 5 | Pure-logic tests `RoleTest`(5), `RateLimiterTest`(6), `TokenHasherTest`(3) compiled with `Role`, `RateLimiter`, `TokenHasher` and run through a **local JUnit shim** (my own `@Test` + assertion stubs and a reflection runner, in `/home/claude/work/shim`, not committed) | **14 passed, 0 failed, 0 skipped**. These are the real test source files, but **not executed by real JUnit 5**. |
| 6 | TS/TSX parse (`ts.createSourceFile` parseDiagnostics) over 55 files in `web/src` + `vite.config.ts`; checker verified to flag a deliberately broken file | **0 syntax errors**. Proves syntax only. |
| 7 | `tsc --noEmit --strict --target ES2022 --ignoreConfig src/lib/session.ts` | **exit 0** (only module with no third-party imports, so fully type-checkable here) |
| 8 | `python3 scripts/gen_feature_registry.py --check` | **OK**: 230 features (50 core + 180), unique ids, statuses valid; 225 PLANNED, 5 IN_PROGRESS, 0 IMPLEMENTED/TESTED/DEPLOYED |
| 9 | grep for hard-coded secrets in config/source | none found (a simple pattern scan, not a real secret scanner) |

## Tests written in this milestone but NOT executed
Backend (JUnit 5 + Mockito, need `mvn test`): `JwtServiceTest` (+2: token-version claim, legacy token), `JwtAuthFilterVersionTest` (3), `RefreshTokenServiceTest` (6: hash-only storage, rotation, reuse→family revoke+audit, expiry, 30-day cap, logout), `RoleServiceTest` (7), `ModerationServiceTest` (6). Existing, unmodified-but-unrun: `PostAccessTest`, `ApiExceptionHandlerTest`, `StoryRepositoryLazyLoadingTest`, `UploadSignatureTest`.
Frontend (Vitest, need `npm ci && npm test`): `api.test.ts` (token attach, no token to third parties, single-flight refresh, rejected refresh, network-down refresh, no retry loop), `SecureImage.test.tsx` (2), and 3 new tests in `app.test.tsx` (reload = signed out without calling the server, refresh token sent on sign-out, silent renewal). Existing tests were edited to start anonymous or with a seeded in-memory session. **They may need small fixes on first real run.**

## Not tested at all (no coverage exists)
Controllers/MockMvc authorization (RBAC per endpoint), block-filtering queries, upload access, moderation endpoints, the SQL scripts, Hibernate `validate` against the SQL, CORS, rate-limit wiring, the Pages workflow, Docker Compose, accessibility, browser behaviour, and every end-to-end journey. **Unauthorized access against a running API has not been attempted.**

## Tests reported by earlier docs (not re-run by me)
The previous `TESTING.md` claimed 63 frontend tests passing and a javac parse in another environment. I cannot confirm either.

## What to run next (please send me the output)
```bash
cd web && npm ci && npm run typecheck && npm run lint && npm test && npm run build && npm audit
cd ../backend && mvn -B test
```
Then, with PostgreSQL: restore a copy of production, run `backend/db/postgres/001_milestone1_additive.sql`, start with `SPRING_PROFILES_ACTIVE=prod`, and exercise: register → login → refresh → logout; viewer cannot post; moderator can resolve a report; follower-only image returns 404 to a stranger.

## Baseline run (audit session)

Environment: Node 22.23.5, Java 21 (JDK present), Maven NOT installed, Maven Central unreachable (DNS failure), no PostgreSQL, no Docker.

| Check | Result |
|---|---|
| `npm ci` | PASS |
| `npm run typecheck` | PASS |
| `npm run lint` | PASS |
| `npm test` (11 files, 143 tests) | PASS (3 consecutive full runs after fix) |
| `npm run build` | PASS |
| `python3 scripts/gen_feature_registry.py --check` | PASS (225 PLANNED, 5 IN_PROGRESS) |
| Backend `mvn test` | **UNVERIFIED**: Maven not available in this environment |
| Backend against PostgreSQL / SQL scripts | **UNVERIFIED**: not run |
| Browser end-to-end | **UNVERIFIED**: not run |

Defect found and fixed: `worlds.test.tsx` "creates a world with the chosen visibility and opens it" failed once in a full-suite run and passed in isolation. Cause: the default 1s `findByRole` timeout under load. Fix: explicit 5s timeout on that one async assertion (assertion itself unchanged). Not reproducible in 3 subsequent full runs.

Registry: `docs/feature-registry.json` was stale (222 PLANNED / 8 IN_PROGRESS). Regenerated from `scripts/gen_feature_registry.py`, now 225 / 5, consistent with `FEATURE_REGISTRY.md`.

## Session 5 evidence (Life Branch) — 2026-12-01, sandbox without Maven Central

Environment: Ubuntu 24, Node 22, OpenJDK 21 (JDK installed via apt), PostgreSQL 16 (apt), Maven 3.8.7 (apt; Maven Central unreachable).

| Check | Command | Result |
|---|---|---|
| Frontend typecheck | `cd web && npx tsc -b --noEmit` | exit 0 |
| Frontend lint | `npx eslint .` | exit 0 |
| Frontend tests | `npx vitest run` | 13 files, **161 passed, 0 failed, 0 skipped** (143 earlier + 6 life/rules + 12 life component) |
| Frontend build | `npm run build` | exit 0 |
| Migrations fresh | `psql -f` 000, 001, 002, 003 on empty PG16 | all succeed; 28 public tables |
| Migrations rerun | all four again | no errors |
| Rollback/reapply | 003 rollback then additive; 001 rollback then additive | succeed |
| Constraints (003) | manual inserts | bad visibility rejected, progress 101 rejected, duplicate habit check-in rejected, owner delete cascades to journeys/habits/check-ins |
| Life logic | plain `javac` + harness (`LifeRules`, stub `LifeGoal`) | 13/13 assertions pass |
| Life backend types | `javac -proc:none` against hand-written Spring/JPA/Jakarta stubs | exit 0 (type/syntax check ONLY) |
| Static scan | script: undefined project types | found and fixed a real error: `WorldAccess` referenced non-existent `WorldRepositories.MemberRepository` |

NOT executed (no Maven Central): `mvn compile`, `mvn test`, JUnit tests `LifeRulesTest`, `LifeAccessTest`, `LifeServicePrivacyTest`, `SchemaValidationTest`; JPQL in `LifeRepositories` is unvalidated; Hibernate `ddl-auto=validate` against migrated schema; no browser/E2E run. The CI workflow (`.github/workflows/ci.yml`: frontend, database, backend jobs with a PostgreSQL 16 service) is written but has never run.

## Session 6 — security fix and clean-extract verification (2026-12-01)

- FIX: `/worlds/**` writes (POST/PUT/PATCH/DELETE) now require role CONTRIBUTOR in `SecurityConfig.CONTENT_WRITE_PATHS`, like posts, stories, uploads and `/life/**`. A VIEWER-role account can no longer create or change worlds. Status: edited; NOT verified by a running backend. No automated test covers it yet (a MockMvc role-gating test is needed once Maven runs).
- Clean extraction of `VibeSphere-2.0-checkpoint-session5.zip` into an empty directory: `npm ci` exit 0, `npm run typecheck` 0, `npm run lint` 0, `npm test` 13 files / 161 passed / 0 failed, `npm run build` 0. Migrations 000-003 on a fresh PostgreSQL 16 database: no errors, 28 tables.
- Maven Central still unreachable here (repo.maven.apache.org, repo1.maven.org and the Google mirror all return HTTP 000; github.com returns 200 but hosts none of the Spring/Hibernate artifacts). No `mvn` result exists. Browser E2E also not run: it needs a running backend and a browser binary download that is blocked.

## Session 7 — Humanity Mind (2026-12-01)

| Check | Command | Result |
|---|---|---|
| Frontend typecheck / lint | `npx tsc -b --noEmit`; `npx eslint .` | exit 0 / exit 0 |
| Frontend tests | `npx vitest run` | 15 files, **183 passed, 0 failed, 0 skipped** (161 earlier + humanity rules + 14 page tests) |
| Migration 004 | `psql -f 004_humanity_mind_additive.sql` after 000-003 on fresh PG16 | succeeds; 34 tables; rerun of all migrations no errors; 004 rollback/reapply OK |
| Constraints (004) | manual SQL | status on non-proposal rejected; bad kind rejected; vote value 2 rejected; duplicate vote rejected; http source URL rejected; owner delete cascades spaces, entries, votes, sources |
| HmRules logic | plain `javac` harness | 21/21 assertions pass |
| Life + Humanity backend types | `javac -proc:none` against hand-written Spring/JPA stubs | exit 0 (type/syntax only) |

NOT executed (no Maven Central): `mvn test` for HmRulesTest, HmAccessTest, HmServicePrivacyTest (written), the JPQL in HmRepositories (incl. `searchVisible`, tally aggregate, escape clauses), Hibernate validate of hm_* entities, live API behaviour, browser E2E. The new `/hm/**` write gating in SecurityConfig is unverified at runtime.

## Session 8 (2026-12-01)

| Check | Command | Result |
|---|---|---|
| Flaky frontend test | `npx vitest run src/worlds.test.tsx` x8 under CPU contention (4 busy loops on 1 core) | **before fix: failed in 4 of 6 runs; after fix: 8 of 8 pass**. Root cause: `findByRole('heading', {name:'New world'})` matched the create dialog's own title, which unmounts on navigation before the assertion ran (a test bug, not a timing limit). Test now asserts the detail page (`tablist` 'World sections', level-1 heading, dialog gone, `GET /worlds/9` made). Also raised RTL `asyncUtilTimeout` to 5 s and vitest `testTimeout` to 20 s as a safety margin |
| Registry criteria | `python3 scripts/gen_feature_registry.py` | OK: 230 features, 0 template-only, validator rejects missing/short/unknown. Statuses unchanged: 216 PLANNED, 14 IN_PROGRESS, 0 IMPLEMENTED/TESTED. Criteria are written; **no feature was promoted** |
| Migration 005 (Mission Earth) | all migrations on fresh PG16; rerun; 005 rollback then re-apply | succeeds; 42 tables; idempotent; rollback/reapply OK |
| Constraint tests 005 | `psql -f backend/db/tests/005_mission_earth_constraints.sql` | **27/27 pass** (VERIFIED needs a verifier who is not the reporter, a time and a method; ESTIMATED needs a method; http/javascript/path-traversal evidence URLs rejected; cascade). Mutation check: dropping `ck_me_impacts_verified` makes it fail with exit 3 naming 3 cases |
| Windows scripts | not executed (no PowerShell here) | see docs/BACKEND_TEST_WINDOWS.md |

Fixed during the session: the first draft of the constraint-test helper recorded results inside the sub-transaction it then rolled back, so positive tests and failures were silently lost (21 of 27 results visible). Results are now recorded after the rollback.

Still NOT done or verified: Mission Earth backend/frontend code, notifications, cross-system integration, Humanity Mind and Possibility Worlds outstanding items, any `mvn` result.

## Session 8, part 2 (2026-12-01): Mission Earth code

| Check | Command | Result |
|---|---|---|
| Pure rules (status transitions, impact verification, evidence URL, never-merged totals, access model) | `javac` + `tools/junit-shim` running `MeRulesTest` | **36/36 executed and passing** (shim, NOT Surefire). Mutation check: disabling "verifier cannot be reporter" turns the suite red (25/26) |
| Backend type-check | `bash scripts/typecheck-earth.sh` | OK, 120 classes: earth package, ContentHider SPI, HmContentHider, MeServiceTest. Against signature-only stubs: proves names/types, **not** Spring/Hibernate behaviour. A planted error is caught |
| Entity fields vs schema | `python3 scripts/check_entities_vs_schema.py` on migrated PG16 | OK, 284 mapped fields across ALL entities exist in the schema (approximates Hibernate validate; types not checked). Wired into CI |
| Frontend | `npx tsc -b --noEmit`, `npx eslint .`, `npx vitest run`, `npm run build` | all pass; **204/204 tests** (183 earlier + 8 rules + 13 page tests). New earth tests passed 6/6 runs under CPU contention. Test found and fixed a duplicated-error UI defect |
| `MeServiceTest` (21 service-level authorization/integrity tests) | needs Maven | **written, NOT executed** |
| `ModerationService` ContentHider patch | needs Maven | **NOT compiled or executed** (class depends on many existing classes) |
| JPQL `findDiscoverable`, Spring wiring, Hibernate validate, security gate for `/earth/**` | needs Maven + PostgreSQL | **NOT verified** |

Not done: migration 006 / notifications, cross-system search/feed, HM entry edit UI, HM/PW outstanding items, per-capability tests beyond those above.

## Session 8, part 3 (2026-12-01): notifications

| Check | Result |
|---|---|
| Migration 006 | applies, idempotent, rollback + re-apply OK on PG16 (43 tables); constraint tests **11/11**; mutation check (drop not-self rule) goes red |
| Pure rules under shim | `MeRulesTest` + `NotificationRulesTest` **41/41 executed**. The test found a real bug (`Set.of(...).contains(null)` threw NPE in `isKnownType(null)` and `MeRules.canTransition(null, ..)`); fixed and regression-tested |
| Type-check | `bash scripts/typecheck-earth.sh` OK, 130 classes |
| Entity vs schema | 294 mapped fields (incl. Notification) all exist |
| Frontend | tsc, eslint, build pass; **209/209 tests**; full suite passed 209/209 under CPU contention (one earlier loaded run hit my own 90 s cap and was inconclusive; the rerun with a 230 s cap passed) |
| NOT verified | `NotificationService`/controller behaviour, `MeServiceTest` notification hooks, setter-injected `ModerationService` change, JPQL, Spring wiring, anything needing Maven. Bottom tab bar now has 8 items and the top bar a new bell link: **layout not checked in a browser** |
