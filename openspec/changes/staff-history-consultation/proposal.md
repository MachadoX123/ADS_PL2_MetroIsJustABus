# Proposal: Staff Activity History Consultation (RF-056)

## Why

RF-055 established immutable historical persistence across `core` (`disruption_history` + per-disruption `GET /api/v1/disruptions/{id}/history`), `ticketing` (ticket type snapshots and immutable `ticket_validations`), and `notifications`. However, operational staff still lacked:

1. A cross-disruption historical activity query endpoint in `core` to review disruption changes across the network without knowing individual disruption IDs in advance.
2. A staff-protected validation history query endpoint in `ticketing` to inspect recorded ticket validations along with each ticket's preserved type snapshot.
3. A dedicated staff UI section in the shared web app (`/staff/history`) and revision timeline inside `/staff/disruptions/:id` to consult historical disruption revisions and validation activity.

## What Changes

- **Core (`DEV/services/core`):**
  - Extends `DisruptionHistoryRepository` with `JpaSpecificationExecutor<DisruptionHistory>` and adds `DisruptionService.queryDisruptionHistory(...)` with reverse-chronological sorting, optional filters (`disruptionId`, `eventType`, `from`, `to`), and bounded `limit` (`1..200`, default `50`).
  - Exposes staff-only `GET /api/v1/staff/history/disruptions` in `StaffController` (`ROLE_STAFF` only, `Cache-Control: no-store`) and advertises `"activity-history"` in `GET /api/v1/staff/overview`.
  - Adds `MethodArgumentTypeMismatchException` handling in `GlobalExceptionHandler` so malformed query parameters consistently return `400 VALIDATION_ERROR`.
  - Continues reusing RF-055's staff-only `GET /api/v1/disruptions/{id}/history`.
- **Ticketing (`DEV/services/ticketing`):**
  - Extends `TicketValidationRepository` with `JpaSpecificationExecutor<TicketValidation>` and exposes `TicketValidation.getOperatorId()`.
  - Adds `TicketValidationService.queryHistory(...)` with reverse-chronological sorting, optional filters (`ticketId`, `plannedTripId`, `serviceDate`, `from`, `to`), bounded `limit` (`1..200`, default `50`), and single-batch lookup of preserved ticket type snapshots (`ticketTypeCode`, `ticketTypeName`) without N+1 queries.
  - Exposes staff-only `GET /api/v1/ticketing/validations` in `TicketValidationController` and enables `GET /api/v1/ticketing/validations` for `ROLE_STAFF` in `TicketingSecurityConfiguration` (`401` unauthenticated, `403` passenger, `Cache-Control: no-store`).
- **Frontend (`DEV/frontend`):**
  - Adds Zod schemas and authenticated API helpers (`getStaffDisruptionHistory`, `getStaffValidationHistory` in `staffApi.ts`; `getDisruptionHistory` / `useDisruptionHistory` in `disruptionApi.ts` / `useDisruptionsApi.ts`).
  - Adds `"activity-history"` card in `StaffDashboard.tsx` linking to `/staff/history`.
  - Adds protected `/staff/history` route (`RequireStaff`) backed by `StaffHistory.tsx` with two tabs (`Disruptions History` and `Ticket Validations`), filters, empty/loading/error states, and links to disruption details — reusing the exact existing Tailwind/shadcn components and visual conventions without adding any new UI libraries.
  - Enhances `DisruptionDetail.tsx` with an inline **Revision History** timeline consuming `GET /api/v1/disruptions/{id}/history`.

## Capabilities

### New Capabilities

- `staff-history-consultation`: RBAC-protected staff consultation of historical disruption revisions and ticket validations across `core`, `ticketing`, and the shared web app.

### Modified Capabilities

- `staff-rbac`: Adds `"activity-history"` operational section to `/api/v1/staff/overview` and protects `/api/v1/staff/history/disruptions` and `/staff/history` for `ROLE_STAFF`.
- `disruption-management`: Surfaces the immutable revision timeline on `/staff/disruptions/:id`.
- `ticket-validation`: Exposes staff-only `GET /api/v1/ticketing/validations` for reading preserved validation history.

## Impact

- `DEV/services/core`: `DisruptionHistoryRepository`, `DisruptionService`, `StaffController`, `GlobalExceptionHandler`, unit and PostgreSQL 16 Testcontainers integration tests (`DisruptionServiceTest`, `StaffHistoryIntegrationTest`).
- `DEV/services/ticketing`: `TicketValidation`, `TicketValidationRepository`, `TicketValidationService`, `TicketValidationController`, `TicketValidationHistoryItemResponse`, `TicketingSecurityConfiguration`, PostgreSQL 16 Testcontainers integration tests (`TicketValidationHistoryQueryIntegrationTest`).
- `DEV/frontend`: `types/disruption.ts`, `features/disruption/disruptionApi.ts`, `features/disruption/useDisruptionsApi.ts`, `features/disruption/DisruptionDetail.tsx`, `features/staff/staffApi.ts`, `pages/StaffDashboard.tsx`, `pages/StaffHistory.tsx`, `App.tsx`, and Vitest unit tests (`StaffDashboard.test.tsx`, `staffApi.test.ts`, `StaffHistory.test.tsx`, `disruptionApi.test.ts`).

## Out of Scope

- Aggregated ticket usage analytics and cross-service line/trip/type filtering (**RF-052**).
- Core database schema changes or new Core Flyway migrations (Core remains at `V18`; Ticketing adds index-only `V7__add_ticket_validations_history_indexes.sql`).
- Adding new frontend UI libraries.

## Traceability Matrix

| Requirement / Assumption | Project Statement Section and Excerpt | Behavior Delivered |
|---|---|---|
| RF-056, AS-27 | *Technical Description* — "Historical information may be relevant for understanding previous system activity and operation." | Staff-only APIs and UI (`/staff/history` and `/staff/disruptions/:id`) to consult historical disruption revisions and recorded ticket validations. |
| RF-017, AS-02, RNF-009 | *Technical Description* — "Operational staff require mechanisms for maintaining network and schedule information" | Strict `ROLE_STAFF` RBAC enforcement (`401` unauthenticated, `403` passenger) on Core and Ticketing endpoints, and `RequireStaff` route protection (`404` for non-staff) in the shared web app. |
| RNF-010 | *Technical Description* — "Passengers may create accounts" | Data minimization: validation history exposes operational ticket snapshot metadata (`ticketTypeCode`, `ticketTypeName`) without leaking passenger personal data. |
