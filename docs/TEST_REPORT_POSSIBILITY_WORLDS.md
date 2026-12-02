# Test report: Possibility Worlds

Environment: Linux sandbox, Node 22.23.5, npm 10.9.9, PostgreSQL 18.6 (embedded binaries, run as an unprivileged user). Java runtime present but **no javac and no Maven**; Maven Central unreachable.

## Frontend (executed)
| Command | Result |
|---|---|
| `npm run typecheck` | pass |
| `npm run lint` | pass |
| `npx vitest run` | **143 passed, 0 failed, 11 files** (app 45, worlds page 14, simulation 23, scenario tree 6, export/import 12, version diff 5, validation 9+9, api 11, format 7, secure image 2) |
| `npm run build` | pass |

## Database (executed)
| Check | Result |
|---|---|
| `001_milestone1_additive.sql` apply | pass |
| `001` rerun (idempotency) | pass |
| `001_milestone1_rollback.sql` | pass |
| `002_possibility_worlds_additive.sql` apply, twice | pass |
| Constraints: invalid visibility, probability 1.5, `javascript:` link, invalid item kind | rejected as designed |
| Valid world and item inserts | accepted |
| Cascade delete from user | pass |

## Backend (NOT executed)
| Check | Result |
|---|---|
| `mvn -B test` | **NOT RUN** (no Maven or javac in the authoring environment) |
| Compilation of `com.vibesphere.api.worlds` | **NOT RUN** |
| `WorldAccessTest` (7 tests) | **NOT RUN** |
| `ScenarioModelValidatorTest` (11 tests) | **NOT RUN** |
| Existing backend tests | **NOT RUN** |

Run and send the output from `docs/TESTING.md`.
