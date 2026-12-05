# Validation — staff operations

## Scope and traceability

The first PL7 acceptance target is NET-S01, followed by NET-S02 and NET-S03 for a complete network editing increment with its failure path. The current execution evidence covers the unchanged application at commit `4532011` and the structure of the OpenSpec change.

| Requirement / scenario | Tasks | Code location | Test identifier | Final result |
|---|---|---|---|---|
| RF-048, NET-S01–NET-S04 | OPS-02–OPS-04 | Core and Frontend | Pending test derivation | Pending |
| RF-049, PLAN-S01–PLAN-S05 | OPS-05–OPS-07 | Core and Frontend | Pending test derivation | Pending |
| RF-050, CAT-S01–CAT-S03 | OPS-08–OPS-10 | Ticketing and Frontend | Pending test derivation | Pending |
| RF-051, DIS-S01 | OPS-11 | Existing Core and Frontend workflow | Pending regression verification | Pending |
| RF-052, REP-S01–REP-S03 | OPS-12–OPS-15 | Core, Ticketing and Frontend | Pending test derivation | Pending PR #15 integration |
| RF-053, PROP-S01–PROP-S03 | OPS-16–OPS-18 | Core, Ticketing, Frontend and Notifications | Pending test derivation | Pending issue #19 integration |
| Staff access, STAFF-S01 | OPS-01 | Core, Ticketing and Frontend | Pending test derivation | Pending |

## Execution evidence

Working tree baseline: `4532011`. The application test suites ran from disposable copies of that commit using Docker context `default`. The checked-in code was identical to the tested baseline when preparing the proposal.

| Check | Command in the working directory or container | Result |
|---|---|---|
| OpenSpec 2.3.0 | `openspec status --change staff-operations` and `openspec validate staff-operations --strict` | All four planning artifacts present. Strict validation passed. |
| PL6 traceability | Compare scenario IDs in the spec with the task references. | All 20 scenarios map to the 19 planned tasks. |
| Core baseline | `mvn -B verify` in Maven 3.9 / Java 21 | 204 tests passed. |
| Ticketing baseline | `mvn -B verify` in Maven 3.9 / Java 21 | 160 tests passed. |
| Frontend baseline | `npm ci`, `npm run lint -- --max-warnings=0`, `npm run test:unit` and `npm run build` in Node 20 | Lint and build passed. 92 tests passed. |

The first implementation evidence entry will record the NET-S01 failing test and the passing run after implementation.

## AI assistance and human decisions

The user confirmed that staff resolve incompatible trips before applying a route change. The specification keeps the existing trip sequence when only timing or metadata changes, including seeded inbound examples. See the [critical review](review.md) for additional findings.

## Remaining verification

Review the OpenSpec artifacts before deriving the feature tests. Run the integrated Compose and Playwright acceptance scenarios with the merged validation and notification dependencies.
