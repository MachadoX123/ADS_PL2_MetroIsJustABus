# .ai/steering/principles.md

## Principles — MetroIsJustABus

1. **Tenant isolation:** every query scoped to the correct tenant/workspace/project/user/resource boundary — no exceptions for joins, caches, or summaries.
2. **Server-side authz always:** verify authorization on the server before business logic; client hints, cached roles, or UI state are never sufficient.
3. **Atomic or compensating:** multi-resource operations must be transactional or explicitly compensated (retries, idempotency, recovery).
4. **Uniqueness in the DB:** enforce uniqueness at the persistence level and in contracts, not only in application code.
5. **Uncertain = out of scope:** no features, files, or workflows based on speculation or convenience.
6. **Validate before trusting:** code, migrations, config, tests, infra must be verified with the appropriate check, never assumed correct.
7. **Resilient by default:** one subsystem's failure must not silently break unrelated functionality — design for degradation, retries, fallbacks, recovery.
8. **Explicit contracts:** APIs, events, schemas, boundaries must be clear, versioned where needed, documented in the source of truth.
9. **Least privilege:** reads, writes, secrets, admin actions limited to exactly what the task needs.
10. **Fallback for real-time:** if a live channel fails, the system must still work via polling, retry, refresh, or manual intervention.
11. **Evidence is engineering:** capture the why, assumptions, verification results, failure modes — traceable history over guesswork.
12. **Clarity over cleverness:** simple, auditable, maintainable solutions beat clever shortcuts.
13. **Requirement beats assumption:** when a requirement conflicts with a general assumption, the requirement wins; do not infer new business rules.
14. **Data as a product:** preserve integrity, provenance, lifecycle boundaries so later changes don't silently corrupt prior decisions.
