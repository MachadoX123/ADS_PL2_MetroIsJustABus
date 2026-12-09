# Design: Staff Activity History Consultation (RF-056)

## Architecture Overview

RF-056 reuses the immutable historical stores established by RF-055 without adding database migrations or coupling `core_db` and `ticketing_db`. The frontend queries each service independently through the existing Nginx API gateway routes (`/api/v1/staff/*`, `/api/v1/disruptions/*` → `core`; `/api/v1/ticketing/*` → `ticketing`).

```
Staff Browser (/staff -> /staff/history & /staff/disruptions/:id)
   │  Authorization: Bearer <staff-jwt>
   ▼
Nginx API Gateway
   ├─► GET /api/v1/staff/overview                 ──► Core (StaffController, ROLE_STAFF)
   ├─► GET /api/v1/staff/history/disruptions      ──► Core (StaffController -> DisruptionService -> core_db.disruption_history)
   ├─► GET /api/v1/disruptions/{id}/history       ──► Core (DisruptionController -> DisruptionService -> core_db.disruption_history)
   └─► GET /api/v1/ticketing/validations          ──► Ticketing (TicketValidationController -> TicketValidationService -> ticketing_db.ticket_validations + tickets snapshots)
```

## API Contracts

### 1. Core — `GET /api/v1/staff/history/disruptions`
- **Authorization:** `ROLE_STAFF` only (`SecurityConfig` matcher on `/api/v1/staff/**` + `@PreAuthorize("hasRole('STAFF')")` + principal role guard).
  - Unauthenticated: `401 UNAUTHORIZED` (`{"error":{"code":"UNAUTHORIZED",...}}`)
  - Passenger JWT: `403 FORBIDDEN` (`{"error":{"code":"FORBIDDEN",...}}`)
- **Query Parameters (all optional):**
  - `disruptionId` (`UUID`) — filter to revisions of a single disruption
  - `eventType` (`CREATED | UPDATED | RESOLVED | BASELINE`)
  - `from` (`Instant`, ISO-8601) — inclusive lower bound on `changedAt`
  - `to` (`Instant`, ISO-8601) — inclusive upper bound on `changedAt`
  - `limit` (`int`, default `50`, valid range `1..200`)
- **Validation (`400 VALIDATION_ERROR`):**
  - `limit < 1` or `limit > 200`
  - `from > to`
  - Malformed UUID, enum, timestamp, or integer (`MethodArgumentTypeMismatchException`)
- **Response (`200 OK`, `Cache-Control: no-store`):**
  - JSON array of `DisruptionHistoryEntryDto` ordered by `changedAt DESC, version DESC, id DESC`.

### 2. Core — `GET /api/v1/disruptions/{id}/history` (reused from RF-055)
- **Authorization:** `ROLE_STAFF` only (`401`/`403`).
- **Response (`200 OK`):** JSON array of `DisruptionHistoryEntryDto` ordered by `version ASC`, consumed by the Revision History section of `DisruptionDetail.tsx`.

### 3. Core — `GET /api/v1/staff/overview`
- Adds `"activity-history"` to `OPERATIONAL_SECTIONS` so `StaffDashboard.tsx` displays the Activity History entry card linking to `/staff/history`.

### 4. Ticketing — `GET /api/v1/ticketing/validations`
- **Authorization:** `ROLE_STAFF` only (`TicketingSecurityConfiguration` `GET /api/v1/ticketing/validations -> hasRole("STAFF")` + `TicketingAuthenticationFilter` Core `/api/v1/auth/me` verification + controller `requireStaff` check).
  - Unauthenticated: `401 UNAUTHORIZED`
  - Passenger JWT: `403 FORBIDDEN`
- **Query Parameters (all optional):**
  - `ticketId` (`UUID`)
  - `plannedTripId` (`UUID`)
  - `serviceDate` (`YYYY-MM-DD`, ISO local date)
  - `from` (`Instant`, ISO-8601) — inclusive lower bound on `validatedAt`
  - `to` (`Instant`, ISO-8601) — inclusive upper bound on `validatedAt`
  - `limit` (`int`, default `50`, valid range `1..200`)
- **Validation (`400 VALIDATION_ERROR`):**
  - `limit < 1` or `limit > 200`, `from > to`, invalid ISO `serviceDate`, or malformed UUID/Instant/integer.
- **Response (`200 OK`, `Cache-Control: no-store`):**
  - JSON array of `TicketValidationHistoryItemResponse` (`validationId`, `ticketId`, `ticketTypeCode`, `ticketTypeName`, `occurrenceId`, `plannedTripId`, `serviceDate`, `operatorId`, `validatedAt`, `outcome`) ordered by `validatedAt DESC, id DESC`.
  - `ticketTypeCode` and `ticketTypeName` are read from `tickets.ticket_type_*_snapshot` (RF-055) via a single batch `findAllById` lookup to avoid N+1 queries and preserve historical names even after catalogue updates.

## Query & Persistence Considerations

- Both `DisruptionService.queryDisruptionHistory` and `TicketValidationService.queryHistory` build dynamic JPA `Specification` predicates strictly for non-null filter parameters (avoiding PostgreSQL's `could not determine data type of parameter` failure on nullable JPQL parameters) and execute via Spring Data's fluent `findBy(spec, q -> q.sortBy(sort).limit(limit).all())` to eliminate redundant `SELECT COUNT(*)` queries.
- Ticketing adds Flyway `V7__add_ticket_validations_history_indexes.sql` creating composite indexes `(validated_at DESC, id DESC)`, `(service_date, validated_at DESC)`, and `(planned_trip_id, validated_at DESC)` on `ticket_validations`.
- All responses are bounded (`1..200`) and return `Cache-Control: no-store` to prevent shared browser/proxy caching of protected staff operational data.

## Frontend UI Design

- Reuses the exact existing Tailwind utility classes, typography, card borders (`bg-white rounded-xl shadow-sm border border-gray-200`), badges, and shadcn/ui primitives (`Button`, `Input`, `Label`, `Alert`, `AlertDescription`) already used in `StaffDashboard.tsx`, `DisruptionsList.tsx`, and `DisruptionDetail.tsx`.
- Exposes optional `from`/`to` date/time range filters on both tabs, displays a discreet truncation notice when returned rows reach the UI limit (`100`), and implements full ARIA `tablist`/`tab`/`tabpanel` wiring (`id`, `aria-controls`, `aria-labelledby`).
- Protected by `<RequireStaff>` on `/staff/history` (non-staff users see `NotFound`, matching `/staff` and `/staff/disruptions`).
- Server state is managed exclusively via TanStack Query (`useQuery`) with Zod runtime validation on all API payloads (`DisruptionHistoryEntrySchema`, `TicketValidationHistoryItemSchema`).
