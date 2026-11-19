# Design

## Context

See proposal.md - Why. Current state: Core Service exists with PostgreSQL database (core_db). Web App exists with React/TypeScript. Nginx gateway routes API traffic. Network data (lines, stops, schedules, planned trips) is not yet exposed via API.

## Goals / Non-Goals

**Goals:**
- Provide read-only REST API for network consultation (lines, stops, schedules, planned trips)
- Maintain ordered stop sequences per line
- Support schedule variation by day of week and operational conditions
- Support unauthenticated access for public network information
- Follow existing API conventions and database patterns
- Integrate with existing Core Service architecture

**Non-Goals:**
- Staff management endpoints for creating/updating lines/stops
- Real-time position tracking (per AS-04)
- Disruption information overlay

## Decisions

### Decision: REST API endpoints structure
**Chosen**: `/api/v1/lines`, `/api/v1/stops`, and `/api/v1/lines/{lineId}/schedules` with standard CRUD-like endpoints for read operations.
**Alternatives**: GraphQL API, gRPC, custom endpoint structure.
**Rationale**: Aligns with existing conventions.md (REST routes at `/api/v1/{resource}` plural). REST provides simple, cacheable endpoints for read-heavy data like network information. Follows the hierarchy Schedule → Planned Trip → Daily Occurrence (RF-006).

### Decision: Data ownership in Core Service
**Chosen**: Lines and stops data stored in Core Service database (core_db).
**Alternatives**: Separate Network Service, distributed across multiple services.
**Rationale**: Network data (lines, stops) is relatively stable information (per AS-21) that forms the foundation of the transit system. Core Service already owns "Rede, horários, disrupções, contas/autenticação e ocupação" per the decomposition in REQUISITOS.md. Adding lines/stops here maintains cohesive ownership.

### Decision: Ordered stop sequences via JPA
**Chosen**: Use JPA with ordered list mapping for stop sequence in Line entity.
**Alternatives**: Separate join table with sequence number, JSON array column.
**Rationale**: JPA's `@OrderColumn` provides native ordering support. Maintains referential integrity through foreign keys. Allows efficient queries for line details with stops in correct order.

### Decision: Unauthenticated access for read endpoints
**Chosen**: Line and stop consultation endpoints are public (no JWT required).
**Alternatives**: Require authentication for all endpoints.
**Rationale**: Per AS-19, network consultation does not require an account. Public network information should be freely accessible. Reduces friction for passengers exploring the system.

### Decision: Schedule hierarchy modeling
**Chosen**: Implement Schedule → Planned Trip → Daily Occurrence hierarchy with Schedule as template, Planned Trip as specific journey, and Daily Occurrence as dated instance.
**Alternatives**: Flat structure, different hierarchical groupings.
**Rationale**: Matches RF-006 requirement. Allows schedules to vary by day of week and operational conditions (RF-005). Enables association of disrupções, validações, and ocupação to specific dates.

### Decision: Error response format
**Chosen**: Standard error shape `{ "error": { "code": "...", "message": "..." } }` with appropriate HTTP status codes.
**Rationale**: Matches existing conventions.md. Provides consistent error handling across the API.

## Data Model

### Entity Relationships

```
Line (1) ---- (N) LineStop (join with sequence) ---- (1) Stop
Line (1) ---- (N) Schedule
Schedule (1) ---- (N) PlannedTrip
PlannedTrip (1) ---- (N) TripStopTime (expected times per stop)
```

### Core Entities

**Line**: id, name, description, isActive
**Stop**: id, name, latitude, longitude, description
**LineStop**: lineId, stopId, sequenceNumber (preserves ordered sequence per RF-003)
**Schedule**: id, lineId, name, dayOfWeek (ENUM: MON-SUN), operationalCondition (holiday, weekend, normal, exceptional), isActive
**PlannedTrip**: id, scheduleId, tripNumber, capacity, direction
**TripStopTime**: plannedTripId, stopId, expectedTime (HH:mm), sequenceNumber

### Key Constraints
- LineStop.sequenceNumber ensures ordered sequence per line
- Schedule supports variation by day of week and operational conditions (RF-005)
- TripStopTime links planned trips to stops with expected times (RF-004)

## Risks / Trade-offs

**[Risk]**: High traffic on public endpoints could impact Core Service performance.
→ **Mitigation**: Nginx rate limiting already configured for public endpoints per conventions.md. Caching can be added at the gateway level if needed.

**[Risk]**: Network data changes could break existing consumers.
→ **Mitigation**: Versioned API (`/api/v1/`) allows for future changes. Database migrations use Flyway with version control per tech-stack.md.

**[Risk]**: Large networks (20 lines, 300 stops per AS-16) could cause slow responses.
→ **Mitigation**: Pagination can be added if needed. Current pilot scale is manageable for full responses.

## Migration Plan

1. **Database**: Create Flyway migrations for `lines`, `stops`, `line_stop`, `schedules`, `planned_trips`, and `trip_stop_times` tables in core_db
2. **Backend**: Add JPA entities, repositories, service layer, and REST controllers for lines, stops, schedules, and planned trips to Core Service
3. **Gateway**: Configure Nginx routes for `/api/v1/lines/*`, `/api/v1/stops/*`, and `/api/v1/lines/{lineId}/schedules/*` to Core Service
4. **Frontend**: Add API client and UI components for network browsing including schedules and trips in Web App
5. **Testing**: Add unit, integration, and E2E tests

Rollback: Database migrations are version-controlled via Flyway. Service deployments can be rolled back via CI/CD pipeline.

## Open Questions

- Should line and stop lists support pagination for large networks, or is the pilot scale sufficient for full responses? **No pagination initially**. Pilot scale is ~20 lines, ~300 stops per AS-16, which is manageable for full responses. Pagination can be added later if performance metrics show it is needed.
- Should we add caching at the gateway or service level for network data? **Yes, service-level caching**. Implement Spring Cache with 5-minute TTL at the Core Service layer for network data (lines, stops, schedules). This reduces database load for frequently accessed, relatively stable data (per AS-21) while maintaining data freshness.
