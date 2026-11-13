# .ai/steering/conventions.md

## Conventions — MetroIsJustABus

## API

- REST routes: `/api/v1/{resource}`, plural (e.g. `/api/v1/lines`).
- Every route declares input AND output schemas: backend DTOs (Java Jakarta / C# FluentValidation), frontend Zod on API payloads.
- Error shape: `{ "error": { "code": "TASK_NOT_FOUND", "message": "..." } }`
- Codes: `400` validation, `401` no auth, `403` no permission, `404` not found, `409` conflict, `422` business rule.

## Database

- Tables plural snake_case; columns snake_case.
- Every table: `id` (uuid), `created_at`, `updated_at`.
- Soft delete only where the spec requires (`deleted_at`).
- Migrations: Flyway for version-controlled SQL migrations; migrations are never edited after they are applied.

## Code

Shared (all services):

- Global exception handler maps every error to the API error shape above (Java: `@RestControllerAdvice`; C#: `IExceptionHandler`).
- Propagate `X-Correlation-ID` across HTTP calls and message headers; include it in every log line (RNF-011).
- Structured JSON logs; never log passwords, tokens, or passenger PII (RNF-009/010).
- Async all the way; thread cancellation through (C#: `CancellationToken` on all async methods).
- Test names: `Method_Scenario_ExpectedResult`.
- Git: one branch per spec task → PR; conventional commits (`feat:`, `fix:`, `test:`, `chore:`).
- Commit format: All commits must explicitly tag the working branch in the message subject (Abordagem A): `<type>(<scope>): [<branch-name>] <description>` (e.g. `feat(frontend): [1-feat-account-creation] implement registration view and form component (TASK-ACC-09)`). When applicable, secondary phase tags may follow the branch tag (e.g. `feat(core): [1-feat-account-creation][PL7] ...`).

### TypeScript / React (Vite)

- Functional components + hooks; named exports. Files: `PascalCase.tsx` components, `camelCase.ts` hooks/utils.
- Server state only in TanStack Query; Zustand only for auth session + UI filters — never duplicate server data.
- shadcn/ui components in `components/ui/`; compose Tailwind classes with `cn()`; no inline styles.
- Mutations via `useMutation` + toast on error; route-level error boundary.

### Java / Spring Boot

- Package by feature; records for DTOs; constructor injection (no field injection).
- `@RestController` + `@Valid` on request bodies; `@Transactional` on multi-write service methods.
- JPA entities stay in the persistence layer; map to DTOs explicitly.
- Tests: JUnit 5 — `MockMvc` for controllers, Testcontainers PostgreSQL for repositories, `@SpringBootTest` for integration.

### C# / .NET

- File-scoped namespaces + implicit usings; records for DTOs; primary constructors for DI.
- Minimal APIs with route groups per resource; FluentValidation via endpoint filter.
- EF Core: scoped `DbContext`, migrations via `dotnet ef`; never hand-edit applied migrations.
- Tests: xUnit + FluentAssertions; `WebApplicationFactory` for API integration tests; Testcontainers for PostgreSQL.

## Testing

- Pyramid per component: unit → integration (API + real PostgreSQL via Testcontainers) → system/e2e (full `docker compose` stack; Playwright for UI flows, REST-level for backend flows).
- Every Gherkin scenario in `.ai/sdd/specs/*/requirements.md` becomes an automated acceptance test.
- Test names strictly follow `Method_Scenario_ExpectedResult` across all unit and integration tests (e.g. `register_duplicateEmail_rejectsWithConflict409`).
- Traceability & Spec Synchronization (No Spec Drift): Test method names derived during implementation (PL7) MUST match 1:1 across test code (`*Test.java`), the `Test identifier` column of `validation.md`, and the task description in `tasks.md`. In PL6 `tasks.md`, describe integration tasks by referencing scenario IDs/goals rather than premature arbitrary method names, and update `tasks.md` immediately upon deriving the final test names in PL7.
- Failure/recovery tests are mandatory (RP-010): payment timeout/failure → saga compensates; duplicate purchase/validation → `Idempotency-Key` rejects; consumer crash → retry → DLQ; Notifications down → rest of system unaffected (RNF-004).
- Static analysis + coverage run on every PR (RP-009).
- Load: validation endpoint sustains ~20 val/s peak (RNF-001).
- Frameworks: frontend Vitest + Testing Library (+ Playwright e2e); Java JUnit 5; C# xUnit.

## CI/CD

- GitHub Actions pipeline on a self-hosted runner in the dev environment (RP-020).
- Stages: build → unit tests + static analysis (quality gate) → integration tests → Docker images tagged with git SHA (code↔artifact↔deploy traceability, RP-018) → auto-deploy to dev → system tests on dev → manual approval gate → deploy to prod (RP-016/017).
- Separate `dev` (auto-deploy) and `prod` (gated) environments (RP-019); reproducible via version-controlled compose/infra config (RP-021/023).
- Deployment strategy: rolling update per service; pipeline checks `/health` after deploy and rolls back on failure (RP-025/027).
- Secrets via environment variables / secrets manager only — never in code or images (RNF-009).
- Local: `docker compose up` runs the full stack (all services + PostgreSQL + RabbitMQ + Mailpit + Nginx).

## AI Interaction Logging

- **Obligatory Automated Logging:** Every AI assistant must record an entry at the end of each interaction turn according to the directives in `.ai/ai-log-template.md`.
- **Log Routing (Git Merge/Rebase Anti-Conflict Rule):**
  - **Feature-Specific Logs:** Interactions regarding requirements, design, tasks, code, tests, or validation of a specific feature MUST be logged in `.ai/sdd/specs/<feature-name>/ai-interaction-log.md`.
  - **Global / Cross-Cutting Logs:** Repository-wide interactions (project kickoff, global architecture steering, shared CI/CD pipelines, team process guides in `PROC/`) MUST be logged in the root `.ai/ai-interaction-log.md`.
- **Schema (5 Required Columns):**
  `| Timestamp | Parte do SDLC | LLM e Agente Usados | Prompt Fornecido pelo Utilizador | Prompt Devolvido pelo Agente |`

