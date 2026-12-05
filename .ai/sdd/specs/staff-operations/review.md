# Specification review — staff operations

The review uses the assignment's *Technical Description* (p. 7), `REQ/REQUISITOS.md`, the existing OpenSpec capabilities and the merged baseline `4532011`. The proposal, scenarios, design and tasks live in `openspec/changes/staff-operations`.

## Substantive findings

| Finding | Identified by | Disposition | Evidence and consequence |
|---|---|---|---|
| An incompatible route edit needs an explicit staff workflow. | Human and AI | Accept | The operator adjusts or deactivates conflicting trips first. The route write returns their IDs and preserves the previous order. |
| Some existing inbound trips are stored in forward order. | AI | Accept | Core migration `V15__seed_planned_trips_and_occurrences.sql` derives stop order directly from `line_stops` for both directions. The specification preserves stored sequences on compatible edits and tests this case. |
| Accepted validation records have no stored line ID. | AI | Accept | The schema in PR #15 has a planned trip ID and a validated timestamp. Core resolves a line to all its stable trip IDs, including inactive records. Ticketing reports accepted validations and distinct tickets. |
| Disruption and capacity operations already have a dashboard entry. | AI | Accept | PRs #17 and #13 provide the flows. RF-051 and the capacity portion of RF-049 use those entry points and regression coverage. |
| Integrated evidence for reporting and delivery still depends on the team's work. | AI | Defer | PR #15 is open and issue #19 is in development. Verify both merged contracts before the related integration tasks are marked complete. |
| OpenSpec 2.3.0 flags three pre-existing configuration rule keys. | AI | Accept | The CLI recognizes `specs`, `proposal`, `design` and `tasks` as artifact keys. This change follows the repository's requirements, validation and archive rules explicitly. Strict validation of the change passes. |

## Traceability

| Source | Requirement | Design area | Tasks | Observable evidence |
|---|---|---|---|---|
| Technical Description, network information; AS-02 | RF-048 | Core network writes and dashboard access | OPS-01–OPS-04 | Staff saves an ordered route. An incompatible edit returns 409 and preserves the stored order. |
| Technical Description, schedule information; AS-03 | RF-049 | Core timetable and existing capacity editor | OPS-05–OPS-07 | The selected public schedule shows the edited trip and its capacity. Retired trips retain historical occurrence references. |
| Technical Description, ticket information; AS-06 | RF-050 | Ticketing catalogue and purchase snapshot | OPS-08–OPS-10 | The current fare applies to new purchases and previously claimed purchases keep their stored amount. |
| Technical Description, disruption management; AS-04 | RF-051 | Existing dashboard workflow | OPS-11 | Staff can reach and complete the disruption lifecycle from the dashboard. |
| Technical Description, ticket usage and validation activity; AS-27 | RF-052 | Ticketing report with a Core line lookup | OPS-12–OPS-15 | Filtered rows and totals match recorded validations, including activity from retired trips. |
| Technical Description, staff changes and notifications; AS-13 | RF-053 | Public data refresh and shared outbox | OPS-16–OPS-18 | A passenger sees the saved change and eligible subscribers receive the corresponding notification after an interruption. |

## Testability challenge — RF-048

1. A route update with a compatible ordered stop list succeeds. A follow-up read returns exactly the submitted order (NET-S02).
2. A route update removes a stop served by an active trip. The response is 409, identifies the trip and leaves the route unchanged. Repeating the edit after deactivating the trip succeeds (NET-S03).
3. Staff attempts to deactivate a stop still included in an active line. The response is 409 and the stop still appears in public line details (NET-S04).

## Review status

The route conflict decision has been confirmed. Human review of the completed OpenSpec artifacts is pending before implementation. The API contract, scenario coverage and required external evidence are available for that review.
