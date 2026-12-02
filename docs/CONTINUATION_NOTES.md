# Continuation notes — session 3 (verification only)

Verified on 2026-12-01 against the attached audited baseline:
- Frontend: `npm ci` OK; `npx tsc --noEmit` exit 0; `npx vitest run` 11 files, 143 passed, 0 failed.
- ESLint: run, no output shown in the tail captured; re-run with exit code before relying on it.
- Registry: 230 entries, 225 PLANNED, 5 IN_PROGRESS (unchanged).
- Backend: 88 Java files. NOT compiled or tested: Maven is not installed, Maven Central is
  unreachable from this sandbox (HTTP 000), no ~/.m2 cache, no PostgreSQL installed.
- Not started: Life Branch, Humanity Mind, Mission Earth.

Blockers: need an environment with Maven Central access (CI or local) to compile the backend.
Next task: Life Branch migration 003 + entities/repos/services/controllers + tests, built
in an environment where `mvn -B test` can run so every step is verified.

## Session 4 (executed, real results)
- FOUND: `backend/db/postgres/000_baseline_core.sql` was NOT in the archive despite earlier reports; fresh install failed
  (`relation "users" does not exist` on 001).
- FIXED: wrote 000 from the JPA entities (users, posts, post_likes, comments, follows, stories, user_blocks, reports).
- VERIFIED on PostgreSQL 16 (apt), fresh DB: 000 -> 001 -> 002 succeed; 18 public tables; re-running all three gives no errors;
  001 rollback then re-apply succeeds.
- NOT verified: Hibernate `ddl-auto=validate` against this schema (needs the backend to run); existing-data preservation;
  constraint tests. Backend still uncompiled: Maven 3.8.7 installed via apt, but Maven Central is unreachable (HTTP 000).
- Environment tip: `apt-get update` then `apt-get install postgresql maven` works here.
- Next: Life Branch (003 migration -> entities -> services -> controllers -> tests) in an environment with Maven Central.

## Session 5 (Life Branch, executed vs unexecuted)
- Added: migration 003 (+rollback), 10 Life entities, repositories, LifeAccess, LifeRules, LifeService, LifeController, DTOs, 3 JUnit test classes + SchemaValidationTest (unrun), web lifeApi/rules/pages/QuickAdd/styles, route /life, nav link, 18 frontend tests (run, pass).
- Security change: `/life/**` added to role-gated write paths (CONTRIBUTOR). `/worlds/**` is NOT gated yet: a VIEWER-role account can still write worlds. FIXED in session 6 (see docs/TESTING.md); still needs a MockMvc test.
- Fixed: WorldAccess dangling repository type.
- Registry: 10 IN_PROGRESS (5 Milestone-1 + PPI-01/03/08/10/13). Nothing is IMPLEMENTED/TESTED.
- Life gaps: notifications, evidence uploads UI (attachment is a link only), member picker shows user ids not names, no edit-after-save for entries/decisions in UI, WEEKLY streak logic, cross-system search/feed integration.
- Humanity Mind, Mission Earth: not started. Possibility Worlds gaps from docs/REMAINING_WORK.md: unchanged.
- First action next session: run `cd backend && mvn -B test` in CI or locally and fix whatever fails, before writing more Java.

## Session 6
- Done: /worlds/** role-gating; clean-extract frontend + migration verification (results in docs/TESTING.md).
- Blocked on the environment, not skipped: Maven build + JUnit, Hibernate validate on PG16, JPQL verification, CI run, browser E2E, backend startup. All need Maven Central or a GitHub runner. The sandbox has no GitHub credentials, so the CI workflow cannot be pushed or run from here.
- Not started: Humanity Mind, Mission Earth, Possibility Worlds gaps, notifications, cross-system integration.

## Session 7 (Humanity Mind)
- Added: migration 004 (+rollback, tested on PG16), 6 hm entities + HmMember/HmVote, HmRepositories, HmAccess, HmRules, HmService, HmController, HmDtos, 3 JUnit classes (unrun), web hmApi/rules/3 pages, routes /humanity, /humanity/:spaceId, /humanity/entries/:entryId, nav "Mind", 22 frontend tests (run, pass). CI updated for 004.
- Registry: 14 IN_PROGRESS (added GCN-05, GCN-12, AKD-11, TST-04; extended GCN-13, TST-01). None IMPLEMENTED/TESTED.
- Humanity gaps: no notifications; no external AI provider; platform REMOVE_CONTENT does not handle HM_* reports; member list shows user ids; entries cannot be edited in the UI; search is substring only (not semantic); no pagination controls in UI beyond first page; no categories table (free-text topic).
- Not started: Mission Earth, Possibility Worlds gaps, notifications, cross-system integration (search/feed/profile), E2E.
- CI cannot be run from this sandbox (no GitHub credentials); the first push to the feature branch will produce the first real `mvn test` result.
