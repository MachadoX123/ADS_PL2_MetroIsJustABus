# Implementation & Validation Tasks: User Account Creation

**Feature Name:** User Account Creation  
**Directory:** `.ai/sdd/specs/account-creation/tasks.md`  
**SDLC Phase:** PL6 — Part 4: Task Decomposition (Preparation for PL7)  
**Status:** Approved for Implementation in PL7

---

## 1. Task Dependency & Execution Graph

```mermaid
flowchart TD
    subgraph BACKEND["Backend Core Service (Java 21 / Spring Boot 3)"]
        T01["TASK-ACC-01: Flyway DB Migration (users table)"]
        T02["TASK-ACC-02: JPA User Entity & Repository"]
        T03["TASK-ACC-03: Security Config & JwtTokenProvider"]
        T04["TASK-ACC-04: DTOs & Global Exception Handler"]
        T05["TASK-ACC-05: AuthService Implementation"]
        T06["TASK-ACC-06: AuthController REST Endpoint"]
        T07["TASK-ACC-07: Backend Unit & Integration Tests"]

        T01 --> T02
        T02 --> T05
        T03 --> T05
        T04 --> T05
        T05 --> T06
        T06 --> T07
    end

    subgraph FRONTEND["Frontend Web Application (React 19 + TypeScript)"]
        T08["TASK-ACC-08: Auth State & TanStack Query Hook"]
        T09["TASK-ACC-09: Register View & Zod Form UI"]

        T06 --> T08
        T08 --> T09
    end

    subgraph SYSTEM["System-Level Validation"]
        T10["TASK-ACC-10: End-to-End Playwright Acceptance Tests"]

        T07 --> T10
        T09 --> T10
    end
```

## 2. Detailed Task Specifications

### TASK-ACC-01: Flyway Database Migration for `users` Table

- **Type:** Implementation (Database / Backend)
- **Repository Area:** `services/core/src/main/resources/db/migration/`
- **Traceability:** `REQ-ACC-01`, `REQ-ACC-02`, `REQ-ACC-05`, `Scenario 1`, `Scenario 2`
- **Dependencies:** None
- **Actionable Description:**  
  Create Flyway migration file `V1__create_users_table.sql` on `core_db` defining the `users` table:
  - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
  - `email VARCHAR(255) NOT NULL`
  - `password_hash VARCHAR(255) NOT NULL`
  - `name VARCHAR(100)`
  - `role VARCHAR(30) NOT NULL DEFAULT 'passenger'`
  - `created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`
  - `updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`  
    Add a unique case-insensitive index on email: `CREATE UNIQUE INDEX idx_users_email_unique ON users(LOWER(email));`.
- **Verifiable Completion Condition:**  
  Database migration runs successfully on PostgreSQL 16 container (`core_db`); table and index verified via `\d users`.

---

### TASK-ACC-02: User JPA Entity and Repository

- **Type:** Implementation (Backend Domain)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/domain/`
- **Traceability:** `REQ-ACC-01`, `REQ-ACC-06`
- **Dependencies:** `TASK-ACC-01`
- **Actionable Description:**  
  Implement the `User` JPA entity matching the `users` schema from `design.md` Section 2.2 (`id`, `email`, `passwordHash`, `name`, `role`, `createdAt`, `updatedAt`). Implement `UserRepository` extending `JpaRepository<User, UUID>` with the method:  
  `Optional<User> findByEmailIgnoreCase(String email)`.
- **Verifiable Completion Condition:**  
  Spring Data JPA repository test (`@DataJpaTest`) persists and retrieves a `User` entity by email ignoring case.

---

### TASK-ACC-03: Security Configuration & JWT Token Provider

- **Type:** Implementation (Security / Backend)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/security/`
- **Traceability:** `REQ-ACC-05`, `REQ-ACC-07`, `RNF-009`
- **Dependencies:** None (can proceed in parallel with TASK-ACC-01)
- **Actionable Description:**
  1. Configure `PasswordEncoder` bean using `BCryptPasswordEncoder(12)`.
  2. Implement `JwtTokenProvider` generating signed JWT tokens with HMAC-SHA256 (`JWT_SECRET`).
  3. Include standard claims: `sub` (user id uuid), `role` (`passenger`), `iat`, and `exp` set strictly to **24 hours**.
  4. Configure Spring Security filter chain to permit unauthenticated access to `POST /api/v1/auth/register` and public timetable endpoints (`GET /api/v1/lines`).
- **Verifiable Completion Condition:**  
  Unit tests verify password matching with BCrypt and that generated JWT tokens decode correctly with expected claims and 24-hour expiration.

---

### TASK-ACC-04: DTOs & Global Exception Handler

- **Type:** Implementation (API Contracts / Backend)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/dto/`, `.../exception/`
- **Traceability:** `REQ-ACC-01`, `REQ-ACC-03`, `REQ-ACC-04`, `REQ-ACC-07`, `Scenario 2`, `Scenario 3`, `Scenario 4`
- **Dependencies:** None
- **Actionable Description:**  
  In direct alignment with `design.md` Section 2.3 and `requirements.md` Section 4 & 5:
  1. Implement `RegisterRequestDto`:
     - `@NotBlank(message = "Email is required") @Email(message = "Invalid email address format") String email`
     - `@NotBlank(message = "Password is required") @Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters long") String password`
     - `@Size(max = 100, message = "Name must not exceed 100 characters") String name`
  2. Implement `RegisterResponseDto(UserSummaryDto user, String token)`.
  3. Implement `UserSummaryDto(UUID id, String email, String name, String role, Instant createdAt)` ensuring `passwordHash` is excluded.
  4. Implement `ApiErrorResponse(ErrorDetails error)` matching `{ "error": { "code": "...", "message": "..." } }`.
  5. Implement `@ControllerAdvice GlobalExceptionHandler`:
     - Map `MethodArgumentNotValidException` to HTTP 400 with code `VALIDATION_ERROR` (`Scenario 3` and `Scenario 4`).
     - Map `EmailAlreadyExistsException` and `DataIntegrityViolationException` to HTTP 409 with code `EMAIL_ALREADY_EXISTS` (`Scenario 2`).
- **Verifiable Completion Condition:**  
  Unit tests verify that validation failures produce HTTP 400 and duplicate email exceptions produce HTTP 409 matching the exact error envelope.

---

### TASK-ACC-05: AuthService Implementation

- **Type:** Implementation (Business Logic / Backend)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/service/`
- **Traceability:** `REQ-ACC-01`, `REQ-ACC-02`, `REQ-ACC-05`, `REQ-ACC-06`, `REQ-ACC-07`, `REQ-ACC-09`
- **Dependencies:** `TASK-ACC-02`, `TASK-ACC-03`, `TASK-ACC-04`
- **Actionable Description:**  
  Implement `AuthService.register(RegisterRequestDto dto)` following the logic defined in `design.md` Section 4:
  1. Normalize email: `String normalizedEmail = dto.email().trim().toLowerCase();` (`REQ-ACC-09`).
  2. Check existing email: if `userRepository.findByEmailIgnoreCase(normalizedEmail).isPresent()`, throw `EmailAlreadyExistsException` (`REQ-ACC-02`).
  3. Hash password using `passwordEncoder.encode(dto.password())` (`REQ-ACC-05`).
  4. Generate user ID via native UUID strategy.
  5. Instantiate `User` with `role = "passenger"` (ignore/disallow external role inputs) (`REQ-ACC-06`).
  6. Persist user via `userRepository.save(user)`.
  7. Generate JWT token via `jwtTokenProvider.generateToken(user)` (`REQ-ACC-07`).
  8. Return `RegisterResponseDto(userSummary, token)`.
- **Verifiable Completion Condition:**  
  Unit tests with mocks pass covering happy path (201), duplicate email exception (409), and role restriction.

---

### TASK-ACC-06: AuthController REST Endpoint

- **Type:** Implementation (API Endpoint / Backend)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/controller/`
- **Traceability:** `REQ-ACC-01`, `REQ-ACC-07`, `Scenario 1`
- **Dependencies:** `TASK-ACC-05`
- **Actionable Description:**  
  Create `AuthController` exposing:
  `POST /api/v1/auth/register` with `@Valid @RequestBody RegisterRequestDto dto`.
  Return `ResponseEntity.status(HttpStatus.CREATED).body(responseDto)`.
- **Verifiable Completion Condition:**  
  Spring MVC test verifies `POST /api/v1/auth/register` is reachable and returns HTTP 201 with body matching `RegisterResponseDto`.

---

### TASK-ACC-07: Backend Unit & Integration Tests

- **Type:** Validation (Testing / Backend)
- **Repository Area:** `services/core/src/test/java/com/metroisjustabus/core/`
- **Traceability:** `REQ-ACC-01` through `REQ-ACC-09`, `Scenario 1`, `Scenario 2`, `Scenario 3`, `Scenario 4`
- **Dependencies:** `TASK-ACC-06`
- **Actionable Description:**  
  Write automated tests using `@SpringBootTest` and `MockMvc` with Testcontainers PostgreSQL strictly adhering to `Method_Scenario_ExpectedResult`:
  1. `register_validPassengerRegistration_returns201Created()`: asserts HTTP 201, user profile, valid JWT, password omitted (`Scenario 1`).
  2. `register_duplicateEmailCaseInsensitive_rejectsWithConflict409()`: registers user, then registers second user with uppercase email; asserts HTTP 409 and `EMAIL_ALREADY_EXISTS` (`Scenario 2`).
  3. `register_duplicateEmailWithWhitespace_rejectsWithConflict409()`: asserts email with surrounding whitespace is normalized before validation and rejected with HTTP 409 (`Scenario 2`, `REQ-ACC-09`).
  4. `register_shortPassword_rejectsWithBadRequest400()`: submits password < 8 chars; asserts HTTP 400 and `VALIDATION_ERROR` (`Scenario 3`).
  5. `register_longPasswordExceeds128Chars_rejectsWithBadRequest400()`: submits password > 128 chars; asserts HTTP 400 and `VALIDATION_ERROR` (`Scenario 3`, DoS protection).
  6. `register_invalidEmailFormat_rejectsWithBadRequest400()`: submits malformed email missing '@' or domain; asserts HTTP 400 and `VALIDATION_ERROR` (`Scenario 4`).
  7. `register_missingLocalPartEmailFormat_rejectsWithBadRequest400()`: submits malformed email missing username before '@'; asserts HTTP 400 and `VALIDATION_ERROR` (`Scenario 4`).
- **Verifiable Completion Condition:**  
  `./mvnw test` executes with 100% pass rate on auth integration tests.

---

### TASK-ACC-08: Frontend Auth Store & API Mutation Hook

- **Type:** Implementation (Frontend Data Layer)
- **Repository Area:** `frontend/src/features/auth/`
- **Traceability:** `REQ-ACC-07`, `Scenario 1`
- **Dependencies:** `TASK-ACC-06`
- **Actionable Description:**
  1. Implement Zustand store `useAuthStore` managing `token: string | null`, `user: UserSummary | null`, and `isAuthenticated: boolean` with `localStorage` persistence.
  2. Implement typed API client `registerUser()` in `authApi.ts` calling `POST /api/v1/auth/register` with Zod validation and structured `AuthApiError` parsing.
  3. Implement TanStack Query mutation hook `useRegisterMutation()` calling `registerUser()`, updating `useAuthStore` on success, and invoking navigation callback.
  4. Write unit tests adhering strictly to `Method_Scenario_ExpectedResult`:
     - `getState_initialLoadWithoutStorage_returnsUnauthenticatedDefaultState`
     - `setAuth_validCredentials_setsAuthenticatedStateAndPersistsSession`
     - `logout_authenticatedSession_clearsStateAndResetsToUnauthenticated`
     - `registerUser_validPassengerPayload_returnsCreatedUserAndToken`
     - `registerUser_conflict409ErrorEnvelope_throwsAuthApiErrorWithSpecificCode`
     - `registerUser_validationError400Envelope_throwsAuthApiErrorWithValidationDetails`
     - `useRegisterMutation_successfulRegistration_transitionsStoreToAuthenticatedAndInvokesNavigation`
- **Verifiable Completion Condition:**  
  `npm run test:unit` in `DEV/frontend/` passes 100% on auth store and mutation tests, verifying state transition from unauthenticated to authenticated upon successful registration.

---

### TASK-ACC-09: React Registration View & Form Component

- **Type:** Implementation (Frontend UI)
- **Repository Area:** `frontend/src/pages/Register.tsx`, `frontend/src/features/auth/RegisterForm.tsx`
- **Traceability:** `REQ-ACC-01`, `REQ-ACC-03`, `REQ-ACC-04`, `RNF-012`
- **Dependencies:** `TASK-ACC-08`
- **Actionable Description:**
  1. Build registration view using Tailwind CSS + shadcn/ui components (`Input`, `Button`, `Alert`, `Label`).
  2. Configure React Hook Form with Zod resolver enforcing client-side validation rules (`registerFormSchema`).
  3. Render inline error messages when client validation fails (`role="alert"`).
  4. Render API error banners when the backend returns 409 (`EMAIL_ALREADY_EXISTS`) or 400 (`VALIDATION_ERROR`).
  5. Add loading state to the submit button during submission (`disabled`, `"Creating account..."`).
  6. Implement component unit tests strictly following `Method_Scenario_ExpectedResult`:
     - `render_initialForm_displaysAllFormFieldsAndSubmitButton`
     - `submit_emptyRequiredFields_displaysClientValidationErrors`
     - `submit_passwordShorterThan8Chars_displaysInlineValidationError`
     - `submit_invalidEmailFormat_displaysInlineValidationError`
     - `submit_duplicateEmailApiError409_displaysConflictAlertBanner`
     - `submit_successfulRegistration_triggersNavigationCallback`
     - `render_unauthenticatedUser_displaysRegistrationHeaderAndForm`
     - `render_authenticatedUser_displaysAlreadySignedInAlert`
- **Verifiable Completion Condition:**  
  `npm run test:unit` in `DEV/frontend/` passes 100% on registration form and view component tests, verifying live client validation, API error handling, and transition to authenticated UI state.

---

### TASK-ACC-10: End-to-End Acceptance Tests (Playwright)

- **Type:** Validation (System / E2E Testing)
- **Status:** Completed (3/3 E2E tests passing against running containerized stack)
- **Repository Area:** `DEV/frontend/e2e/auth-register.spec.ts`
- **Traceability:** `REQ-ACC-01`, `REQ-ACC-08`, `Scenario 1`, `Scenario 2`, `Scenario 5`
- **Dependencies:** `TASK-ACC-07`, `TASK-ACC-09`
- **Actionable Description:**  
  Implement Playwright E2E test suite running against the containerized stack, strictly adhering to `Method_Scenario_ExpectedResult`:
  1. `viewLines_unauthenticatedVisitor_allowsPublicAccessWithoutLogin`: visitor loads `/lines` and views public transit schedules without logging in (`REQ-ACC-08`, `Scenario 5`).
  2. `register_validPassengerCredentials_redirectsToDashboardWithAuthenticatedSession`: visitor navigates to `/register`, inputs unique credentials, submits, redirects to `/dashboard`, and verifies persistent session (`REQ-ACC-01`, `Scenario 1`).
  3. `register_duplicateEmailSubmission_displaysConflictAlertBanner`: visitor submits registration with an already-registered email, asserting that the alert _"Unable to register with this email. If you already have an account, please try signing in."_ appears without redirection (`REQ-ACC-02`, `Scenario 2`).
- **Verifiable Completion Condition:**  
  `npx playwright test` in `DEV/frontend/` passes 100% in headless Chromium and in the CI/CD pipeline (`cd-dev.yml` system-tests stage).

---

## 3. Explicitly Deferred / Blocked Tasks (Out of Scope for MVP)

The following items are documented as **unresolved / deferred** to prevent silent assumptions:

| Deferred Item                           | Reason                                                                           | Status                   |
| --------------------------------------- | -------------------------------------------------------------------------------- | ------------------------ |
| **Password Reset / Forgot Password**    | Not specified in project statement; deferred per `.ai/steering/principles.md`.   | **Deferred** to post-MVP |
| **Email Verification Link Loop**        | Requires active email delivery pipeline; deferred to avoid blocking PL7 on SMTP. | **Deferred**             |
| **Social Login (Google / Apple OAuth)** | Third-party dependency violating self-hosted requirement.                        | **Rejected**             |
| **Account Soft Deletion API**           | Requires integration with historical validation data retention policies.         | **Deferred**             |
