# Proposal

## Why

Staff already manage disruptions and trip capacity from the shared dashboard. They need the same workspace to maintain the network and timetable, manage fares and understand how passengers use tickets. Passengers need to see the resulting operational information and receive notifications for relevant changes.

## What Changes

- Add staff workflows for lines, stops, ordered routes, schedules and planned trips. Keep trip capacity in the existing editor and preserve IDs used by occurrence and validation history.
- Add staff catalogue editing for the four existing ticket types and a report of accepted validations filterable by period, line, trip and ticket type.
- Verify the existing dashboard workflow for listing, creating, updating and resolving disruptions.
- Make passenger views reflect saved changes and integrate schedule and disruption notifications with the Notifications service.

## Capabilities

### New Capabilities

- `staff-operations` — staff maintenance of the network, timetable and catalogue, access to disruption management and validation activity, and propagation of operational changes.

### Modified Capabilities

The existing `network-consultation` and `disruption-management` capabilities supply the public queries and disruption workflow used by this change.

## Impact

- **Core** owns network and schedule writes, keeps historical references and records relevant changes in its transactional outbox.
- **Ticketing** owns catalogue updates and validation reporting. The report depends on the accepted-validation records from PR #15. Core provides line-to-trip membership through an authenticated API.
- **Frontend** adds staff routes to the existing dashboard and refreshes the affected passenger queries. **Notifications** owns subscription matching and delivery under issue #19.

## Scope boundaries

Work in this change covers staff workflows and their effects on passenger views. Ticket eligibility rules, new fare products, new notification channels and timetable version history belong to separate changes.

## Traceability

Sources are the *Technical Description* on page 7 of the assignment in the repository (`Automated_Software_Development_Project_Complete.v1.1.pdf`) and section 1.9 of `REQ/REQUISITOS.md`.

| Requirement | Priority and assumption | Source phrase | Change |
|---|---|---|---|
| RF-048 | Must · AS-02 | “maintaining network and schedule information” | Maintain lines, stops and their order. |
| RF-049 | Must · AS-03 | “maintaining network and schedule information” | Maintain timetables, planned trips and capacity. |
| RF-050 | Must · AS-06 | “managing ticket-related information” | Edit the catalogue of four ticket types. |
| RF-051 | Must · AS-04 | “registering and managing disruptions” | Verify the existing dashboard workflow merged in PR #17. |
| RF-052 | Must · AS-27 | “ticket usage and validation activity” | Report recorded accepted validations and usage. |
| RF-053 | Must · AS-13 | “may affect information already being used by passengers” | Refresh public views and verify notifications where applicable. |
