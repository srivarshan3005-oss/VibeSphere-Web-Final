# Release notes: Possibility Worlds (first system of VibeSphere 2.0)

This release contains **one** of the four VibeSphere 2.0 systems. It is not the complete 2.0 product.

## Added
- Possibility Worlds: worlds, scenarios, branches, simulation, comparison, risks and uncertainty, evidence, collaboration, version history, export and import.
- Database migration `002_possibility_worlds_additive.sql` (new tables only).
- Frontend routes: `/worlds`, `/worlds/:id`, `/worlds/:id/scenarios/:scenarioId`.

## Fixed
- Lint error in `web/src/lib/api.test.ts` (`prefer-const`).

## Not included
- Life Branch, Humanity Mind, and Mission Earth. Not started.
- The other 222 registry features. Still PLANNED.
- Real-time collaboration (not implemented, not claimed).
- AI features (not implemented, not claimed).

## Known issues
- The backend Java has not been compiled or run in the authoring environment. Expect compile or test failures until verified.
- Import is not transactional (see POSSIBILITY_WORLDS.md).
- Member management takes a numeric user id; there is no user search picker.
