# Remaining work (honest list)

## Blocking the next release
1. Compile and run the backend (`mvn -B test`) and fix every error and failure. This is the main unverified risk.
2. End-to-end test: browser against the running backend and PostgreSQL, covering create, collaborate, permissions, export/import.

## Possibility Worlds gaps
- Transactional import endpoint (currently not transactional).
- Member picker by username instead of numeric id.
- Timeline visualization.
- Arrow-key tree navigation.
- Server-side simulation for very large runs (currently in-browser).

## Not started
- Life Branch
- Humanity Mind
- Mission Earth
- 222 other registry features (PLANNED)
- AI features (optional by design; not started)
- Deployment verification (Docker, Render, Netlify) beyond the existing configuration

## Required before any "complete product" claim
Every item in the registry needs implementation, tests, and evidence. Until then the product is partial.


## Status update (session 5)
Life Branch: backend + frontend written; frontend verified, backend only type-checked against stubs. See docs/CONTINUATION_NOTES.md.
Still not started: Humanity Mind, Mission Earth, notifications, cross-system integration, 220 of 230 registry capabilities.

Session 7: Humanity Mind backend + frontend written (frontend tested; backend type-checked only). Still not started: Mission Earth, notifications, cross-system integration, ~216 of 230 capabilities.

## Session 8 update (2026-12-01)

Done and verified: flaky `worlds.test.tsx` root-caused and fixed (see TESTING.md); specific acceptance criteria for all 230 IDs
(statuses unchanged); migration 005 + rollback + 27 constraint tests on PostgreSQL 16 (wired into CI); Windows runbook and
scripts for local backend tests (written, not executed on Windows).

Next, in order (all still NOT started): Mission Earth entities/repositories/services/controllers (MeRules for status transitions and
impact verification, SecurityConfig gating) and tests; migration 006 notifications; Mission Earth frontend; Humanity Mind entry edit UI,
HM notifications, moderator REMOVE_CONTENT for HM reports; Possibility Worlds transactional import, member picker, timeline;
cross-system search/feed/profile; per-capability implementation and tests; first real `mvn test` result (CI or the Windows scripts).

## Session 8, part 2 update

Mission Earth now exists end to end but is UNVERIFIED on the backend: migration 005, 8 entities, repositories, MeRules (executed),
MeAccess, MeService, MeController, MeContentHider, ContentHider SPI (+ HmContentHider), `/earth/**` in the viewer-write gate,
web pages/components/rules/tests (204 passing). Registry: 22 IN_PROGRESS, 208 PLANNED, 0 IMPLEMENTED/TESTED.

FIRST THING NEXT SESSION: get a real `mvn -B test` result (CI on the branch, or `scripts/windows/run-backend-tests.ps1`) and fix what it finds
(likely: ModerationService patch, MeServiceTest mocks, JPQL, Hibernate validate).
Then: migration 006 + notifications (events: mission join, update reply, impact review decisions, moderator actions, invitations; re-check read
access on fetch so no private leakage); Mission Earth gaps (observations PCI-10, volunteer roles PCI-03, consultation PCI-13, risks PCI-14,
mission search in universal search); cross-system search/feed/profile; HM entry edit UI + HM notifications; Possibility Worlds transactional import,
member picker, timeline; then work through the PLANNED registry entries one by one with tests.

Sandbox notes: PostgreSQL stops between tool calls (start it inside each command, see /tmp/pgup.sh pattern: pg_ctlcluster 16 main start);
JDK 21 and PostgreSQL 16 install via apt; Maven Central is unreachable.

## Session 8, part 3 update

Notifications exist (migration 006, notify package, MeService hooks, web page + badge) but Humanity Mind and Possibility Worlds do not emit events
yet, and nothing backend is Maven-verified. Registry: 23 IN_PROGRESS / 207 PLANNED / 0 IMPLEMENTED or TESTED.
Next after the first `mvn test` result: emit HM_REPLY / HM_DECISION from HmService, user notification preferences, browser check of the nav/top bar on
mobile, universal search + activity feed (APC-01/02), HM entry edit UI, Possibility Worlds gaps, then the PLANNED registry items with tests.
