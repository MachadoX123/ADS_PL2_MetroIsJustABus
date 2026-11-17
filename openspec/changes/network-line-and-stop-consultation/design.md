# Design

## Context

See proposal.md - Why. Current state: Core Service exists with PostgreSQL database (core_db). Web App exists with React/TypeScript. Nginx gateway routes API traffic. Network data (lines, stops) is not yet exposed via API.

## Goals / Non-Goals

**Goals:**
- Provide read-only REST API for network consultation
- Maintain ordered stop sequences per line
- Support unauthenticated access for public network information
- Follow existing API conventions and database patterns
- Integrate with existing Core Service architecture

**Non-Goals:**
- Schedule and planned trip consultation (separate capability)
- Staff management endpoints for creating/updating lines/stops
- Real-time position tracking (per AS-04)
- Disruption information overlay

## Decisions

### Decision: REST API endpoints structure
**Chosen**: `/api/v1/lines` and `/api/v1/stops` with standard CRUD-like endpoints for read operations.
**Alternatives**: GraphQL API, gRPC, custom endpoint structure.
**Rationale**: Aligns with existing conventions.md (REST routes at `/api/v1/{resource}` plural). REST provides simple, cacheable endpoints for read-heavy data like network information. matches existing Core Service patterns.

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

### Decision: Error response format
**Chosen**: Standard error shape `{ "error": { "code": "...", "message": "..." } }` with appropriate HTTP status codes.
**Rationale**: Matches existing conventions.md. Provides consistent error handling across the API.

## Risks / Trade-offs

**[Risk]**: High traffic on public endpoints could impact Core Service performance.
→ **Mitigation**: Nginx rate limiting already configured for public endpoints per conventions.md. Caching can be added at the gateway level if needed.

**[Risk]**: Network data changes could break existing consumers.
→ **Mitigation**: Versioned API (`/api/v1/`) allows for future changes. Database migrations use Flyway with version control per tech-stack.md.

**[Risk]**: Large networks (20 lines, 300 stops per AS-16) could cause slow responses.
→ **Mitigation**: Pagination can be added if needed. Current pilot scale is manageable for full responses.

## Migration Plan

1. **Database**: Create Flyway migrations for `lines` and `stops` tables in core_db
2. **Backend**: Add JPA entities, repositories, service layer, and REST controllers to Core Service
3. **Gateway**: Configure Nginx routes for `/api/v1/lines/*` and `/api/v1/stops/*` to Core Service
4. **Frontend**: Add API client and UI components for network browsing in Web App
5. **Testing**: Add unit, integration, and E2E tests

Rollback: Database migrations are version-controlled via Flyway. Service deployments can be rolled back via CI/CD pipeline.

## Open Questions

- Should line and stop lists support pagination for large networks, or is the pilot scale sufficient for full responses?
- Should we add caching at the gateway or service level for network data?
