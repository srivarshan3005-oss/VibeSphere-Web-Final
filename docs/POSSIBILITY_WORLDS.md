# Possibility Worlds

Status: **IN_PROGRESS**. The browser side is implemented and tested. The backend is written but has **not been compiled or run** in the authoring environment. See "Verification status" below.

## What a user can do

- Create, edit and delete worlds (owner only for delete and visibility).
- Set visibility: PRIVATE, SHARED, or PUBLIC.
- Record assumptions, constraints, risks, uncertainties and opportunities, with optional probability (0 to 1) and impact (1 to 5). Risks are ranked by probability × impact.
- Create scenarios with variables (low, base, high), linear dependencies, outcome weights and fixed values (overrides).
- Branch scenarios: a scenario can branch from another. The branch tree shows the structure.
- Simulate a scenario: reproducible runs from a seed, with mean, percentiles, range, and sensitivity (which variable moves the outcome most).
- Compare up to 10 scenarios by their outcomes and differences.
- Attach evidence (name, http(s) link, note) to the world, an item, or a scenario.
- Add collaborators as VIEWER or EDITOR (owner only).
- View version history and compare any two versions field by field.
- Export a world to JSON and import it as a new world.

## Simulation model

Each scenario model is JSON:

```json
{
  "variables": [{ "key": "demand", "label": "Demand", "low": 50, "base": 100, "high": 150 }],
  "dependencies": [{ "from": "price", "to": "demand", "weight": -2 }],
  "outcome": [{ "variable": "demand", "weight": 1 }],
  "overrides": { "demand": 150 }
}
```

- Outcome = sum of weight × variable value.
- Dependencies are linear and propagate change relative to each source variable's base value. They must form a DAG (cycles are rejected).
- Overrides are held fixed during sampling.
- Runs sample each free variable uniformly between low and high.

**Every result is labelled as a simulation.** It is not a prediction. The UI states the assumptions and limitations next to each result.

## Permissions

| Action | Owner | Editor | Viewer | Public (signed-in) | Stranger |
|---|---|---|---|---|---|
| Read | yes | yes | yes | yes (PUBLIC only) | no |
| Edit content | yes | yes | no | no | no |
| Delete world, change visibility, manage members | yes | no | no | no | no |

Hidden or missing worlds return 404, so private worlds are not revealed.

## Export and import

- Export format: `vibesphere.possibility-world`, version 1, JSON.
- Export contains content only. It contains no user ids, owners, members, access rules or history.
- Import validates the whole file and lists every problem before anything is created.
- Import always creates a **private** world owned by the importing user. Ownership, visibility and members in the file are ignored.

Known limitation: the server has no transactional import endpoint. An import that fails part way leaves a partly created world, and the UI says so. Retry by deleting the partial world and importing again.

## Verification status

| Area | Status | Evidence |
|---|---|---|
| Simulation core | Tested | `simulation.test.ts`, 23 tests passing |
| Scenario tree | Tested | `scenarioTree.test.ts`, 6 tests passing |
| Version diff | Tested | `versionDiff.test.ts`, 5 tests passing |
| Export/import | Tested | `exchange.test.ts`, 12 tests passing |
| Form validation | Tested | `validation.test.ts` |
| Pages and flows (mocked API) | Tested | `worlds.test.tsx`, 14 tests passing |
| SQL migration 002 | Tested on PostgreSQL 18 | applies twice; constraints verified |
| Backend Java (entities, controller, validator) | **NOT COMPILED, NOT RUN** | written by reading; expected to need fixes |
| Backend permission and validator unit tests | **NOT RUN** | `WorldAccessTest`, `ScenarioModelValidatorTest` written |
| End-to-end (browser with real API and database) | **NOT RUN** | not yet attempted |

## Running the backend tests

See `docs/TESTING.md`. On Windows, from the `backend` folder: `mvn -B test`. Send the full output if anything fails.
