# Validation — User Account Creation

## Scope and traceability

**Selected complete scenario(s):** Scenario 1 — Successful passenger account registration (Happy Path)  
*Description:* An unauthenticated visitor submits valid registration data (email, password >= 8 characters, and name), receiving an HTTP `201 Created` response containing the user profile (id, email, name, role `passenger`, without password hash) and a signed 24h JWT authentication token.

**All paths are inside of the DEV folder**

| Requirement / scenario | Task | Code location | Test identifier | Final result |
|---|---|---|---|---|
| `REQ-ACC-01`, `Scenario 1` | `TASK-ACC-01` | `services/core/src/main/resources/db/migration/V1__create_users_table.sql` | `MigrationValidationTest` | Not run |
| `REQ-ACC-01`, `REQ-ACC-06` | `TASK-ACC-02` | `services/core/src/main/java/.../domain/User.java`, `UserRepository.java` | `UserRepositoryTest` | Not run |
| `REQ-ACC-05`, `REQ-ACC-07` | `TASK-ACC-03` | `services/core/src/main/java/.../security/JwtTokenProvider.java` | `JwtTokenProviderTest` | Not run |
| `REQ-ACC-01`, `REQ-ACC-04`, `REQ-ACC-07` | `TASK-ACC-04` | `services/core/src/main/java/.../dto/RegisterRequestDto.java`, `RegisterResponseDto.java` | `DtoValidationTest` | Not run |
| `REQ-ACC-01`, `REQ-ACC-05`, `REQ-ACC-06`, `REQ-ACC-07` | `TASK-ACC-05` | `services/core/src/main/java/.../service/AuthService.java` | `AuthServiceTest` | Not run |
| `REQ-ACC-01`, `REQ-ACC-07`, `Scenario 1` | `TASK-ACC-06` | `services/core/src/main/java/.../controller/AuthController.java` | `AuthIntegrationTest#testSuccessfulRegistration` | Not run |
| `REQ-ACC-01`, `REQ-ACC-07`, `Scenario 1` | `TASK-ACC-07` | `services/core/src/test/java/.../AuthIntegrationTest.java` | `testSuccessfulRegistration` | Not run |

---

## Execution evidence

**Working directory and prerequisites:**
- Working directory: `services/core` (or project root via Docker)
- Prerequisites: Java 21 LTS, Maven wrapper (`./mvnw`), PostgreSQL 16 container (`core_db`) running on port 5432.

- **Initial command:** `<exact command to execute in Part 2, e.g. ./mvnw test -Dtest=AuthIntegrationTest#testSuccessfulRegistration>`  
  **Result:** `<actual result; expected failing baseline showing missing controller/service/table>`

- **Final command(s):** `<exact command(s) after implementation in Part 4>`  
  **Result:** `<actual counts/status, 100% tests passing, short output excerpt>`

---

## AI assistance and human decisions

- **Tool/model and representative instruction(s):**  
  Gemini 3.8 Flash (High) via Antigravity Agent. Instruction: Review PL6 artifacts, select minimum acceptance scenario, map tasks and components, and initialize working `validation.md` according to PL7 guidelines.
- **Human review and significant decision(s):**  
  - Selected **Scenario 1 (Happy Path)** as the primary target because it exercises the complete vertical slice (HTTP Endpoint -> Validation -> Service -> Hashing/JWT -> Repository -> Database).
  - Confirmed expected response contract: HTTP `201 Created` with body `{ "user": { "id", "email", "name", "role": "passenger", "createdAt" }, "token": "..." }`.
  - Reaffirmed that staff accounts are excluded from public registration and email verification loop is deferred to post-MVP.
- **Artifact refinements, if any:**  
  None required; PL6 `requirements.md`, `design.md`, and `tasks.md` are aligned and ready for execution.

---

## Limitations and reflection

- **Remaining work:** Negative validation scenarios (`Scenario 2` duplicate email conflict, `Scenario 3` short password, `Scenario 4` invalid email format), frontend registration UI (`TASK-ACC-09`), and Playwright E2E tests (`TASK-ACC-10`) are marked as subsequent increments once Scenario 1 passes.
- **Reflection:** Scoping strictly to Scenario 1 allows establishing a solid, executable failing test baseline first (Part 2) before writing production code, adhering to the Specification-Driven Development (SDD) workflow.
