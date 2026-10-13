# .ai/steering/principles.md

## Principles — MetroIsJustABus

1. Never expose one workspace's data to another. Every query must be scoped to the correct tenant, workspace, project, user, or resource boundary; no exceptions for joins, aggregations, caches, or summaries.
2. Verify authorization on the server, always, before business logic. A client-side hint, cached role, or UI state is never sufficient authority.
3. Operations that touch more than one resource must be atomic or explicitly compensating. Use transactions when the data model requires them; otherwise model retries, idempotency, and recovery intentionally.
4. Uniqueness rules live in the database and service contracts, not only in application code. Application-layer checks are never a substitute for persistence-level constraints.
5. If you are uncertain whether something is in scope, it is not. Do not add features, files, or workflows based on speculation or convenience.
6. Validate generated work before trusting it. Code, data migrations, configuration, tests, and infrastructure changes must be checked with the appropriate verification step, not assumed correct.
7. Keep the system resilient by default. Failures in one subsystem must not silently break unrelated functionality; design for degradation, retries, fallbacks, and recovery.
8. Prefer explicit contracts over implicit behavior. APIs, events, schemas, and boundaries must be clear, versioned where needed, and documented in the source of truth.
9. Respect the least-privilege rule. Access to reads, writes, secrets, and administrative actions must be limited to exactly what is needed for the task.
10. Every real-time or event-driven workflow needs a fallback. If a live channel fails, the system must still work through polling, retry, refresh, or manual intervention.
11. Evidence is part of engineering. Capture the why, assumptions, verification results, and failure modes so future agents can reason from traceable history rather than guesswork.
12. Prefer clarity over cleverness. Simple, auditable, maintainable solutions are more reliable than clever shortcuts that hide complexity or make validation harder.
13. When a requirement conflicts with a general assumption, the requirement wins. Do not infer new business rules beyond the specified scope.
14. Treat data as a product. Preserve integrity, provenance, and lifecycle boundaries so that a later change does not silently corrupt prior decisions or hidden dependencies.
