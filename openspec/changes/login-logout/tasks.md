# Implementation Tasks: User Login and Logout

## 1. Task Dependency Graph

```mermaid
graph TD
    T01["TASK-AUTH-01: Backend DTOs & Exception<br/>(LoginRequestDto, LoginResponseDto, InvalidCredentialsException)"]
    T02["TASK-AUTH-02: Backend AuthService Login<br/>(Credential verification & JWT generation)"]
    T03["TASK-AUTH-03: Backend AuthController Endpoint<br/>(POST /api/v1/auth/login)"]
    T04["TASK-AUTH-04: Backend Integration Tests<br/>(MockMvc + Testcontainers Happy Path & Failures)"]
    T05["TASK-AUTH-05: Frontend Types & API Client<br/>(LoginRequest/Response schemas, loginUser)"]
    T06["TASK-AUTH-06: Frontend UI Components<br/>(LoginForm, loginSchema, useLoginMutation)"]
    T07["TASK-AUTH-07: Frontend Navigation & Logout<br/>(Navbar Logout button, session termination)"]
    T08["TASK-AUTH-08: Frontend Unit & Component Tests<br/>(Vitest for LoginForm, useAuthStore, authApi)"]
    T09["TASK-AUTH-09: End-to-End System Tests<br/>(Playwright Login & Logout flows)"]

    T01 --> T02
    T02 --> T03
    T01 --> T04
    T02 --> T04
    T03 --> T04
    T01 --> T05
    T05 --> T06
    T06 --> T07
    T06 --> T08
    T07 --> T08
    T03 --> T09
    T07 --> T09
```

---

## 2. Actionable Task Breakdown

- [x] **TASK-AUTH-01: Create backend login DTOs and exception mapping**
  * **Type:** Backend Development
  * **Repository Area:** `DEV/services/core/src/main/java/com/metroisjustabus/core/`
  * **Traceability:** `RF-057`, Scenarios 1, 2, 3, 4
  * **Dependencies:** None
  * **Description:** Create `LoginRequestDto` record with Jakarta Bean Validation (`@NotBlank`, `@Email`, `@Size(max = 128)`) and `LoginResponseDto` record. Create `InvalidCredentialsException` and update `GlobalExceptionHandler` to map it to HTTP 401 Unauthorized with standard `ApiErrorResponse` (`code = "INVALID_CREDENTIALS"`).
  * **Completion Condition:** Unit tests in `GlobalExceptionHandlerTest` pass confirming HTTP 401 mapping and DTO validation.

- [x] **TASK-AUTH-02: Implement credential verification and login in AuthService**
  * **Type:** Backend Development
  * **Repository Area:** `DEV/services/core/src/main/java/com/metroisjustabus/core/service/`
  * **Traceability:** `RF-057`, `RF-016`, Scenarios 1, 2, 3
  * **Dependencies:** `TASK-AUTH-01`
  * **Description:** Add `login(LoginRequestDto)` to `AuthService`. Normalize email with `.toLowerCase().trim()`, look up user in `UserRepository`. Verify password hash with `passwordEncoder.matches()`. On failure, throw `InvalidCredentialsException`. On success, generate JWT via `jwtTokenProvider.generateToken(user)` and return `LoginResponseDto`.
  * **Completion Condition:** Unit tests in `AuthServiceTest` pass verifying successful token generation and rejection of wrong password or non-existent email.

- [x] **TASK-AUTH-03: Expose POST /api/v1/auth/login endpoint in AuthController**
  * **Type:** Backend Development
  * **Repository Area:** `DEV/services/core/src/main/java/com/metroisjustabus/core/controller/`
  * **Traceability:** `RF-057`, Scenarios 1, 4
  * **Dependencies:** `TASK-AUTH-02`
  * **Description:** Add `@PostMapping("/login")` method in `AuthController` accepting `@Valid @RequestBody LoginRequestDto` and returning `ResponseEntity.ok(authService.login(dto))`.
  * **Completion Condition:** Controller compiles and routes requests to `AuthService`.

- [x] **TASK-AUTH-04: Automated backend integration tests for login scenarios**
  * **Type:** Backend Integration Testing
  * **Repository Area:** `DEV/services/core/src/test/java/com/metroisjustabus/core/auth/`
  * **Traceability:** `RF-057`, Scenarios 1, 2, 3, 4
  * **Dependencies:** `TASK-AUTH-03`
  * **Description:** Write executable Spring Boot integration tests using `MockMvc` and real PostgreSQL Testcontainers. Test names must follow `Method_Scenario_ExpectedResult`:
    * `login_validPassengerCredentials_returns200WithJwtAndProfile`
    * `login_incorrectPassword_returns401WithInvalidCredentialsCode`
    * `login_unregisteredEmail_returns401WithInvalidCredentialsCode`
    * `login_invalidEmailFormat_returns400WithValidationError`
  * **Completion Condition:** All integration tests pass against live PostgreSQL container.

- [x] **TASK-AUTH-05: Create frontend TypeScript types, Zod schemas, and API client**
  * **Type:** Frontend Development
  * **Repository Area:** `DEV/frontend/src/`
  * **Traceability:** `RF-057`, Scenarios 1, 4
  * **Dependencies:** `TASK-AUTH-01`
  * **Description:** Define `LoginRequest`, `LoginResponse`, and `LoginResponseSchema` in `types/auth.ts`. Implement `loginSchema.ts` with Zod validation. Add `loginUser(payload: LoginRequest): Promise<LoginResponse>` in `features/auth/authApi.ts` with proper error handling and `AuthApiError` extraction.
  * **Completion Condition:** Type checks pass with `npm run type-check`.

- [x] **TASK-AUTH-06: Implement LoginForm component and useLoginMutation hook**
  * **Type:** Frontend Development
  * **Repository Area:** `DEV/frontend/src/features/auth/`
  * **Traceability:** `RF-057`, `RNF-012`, Scenarios 1, 2, 3, 4
  * **Dependencies:** `TASK-AUTH-05`
  * **Description:** Create `useLoginMutation.ts` integrating TanStack Query and `useAuthStore.setAuth(token, user)`. Create `LoginForm.tsx` using Tailwind CSS and shadcn/ui components (`Input`, `Button`, `Alert`), handling submission, loading state, error alert banners, and redirecting on success. Create `/login` route page.
  * **Completion Condition:** Form renders cleanly, validates inputs, and submits to API.

- [x] **TASK-AUTH-07: Implement navigation header with authentication state and Logout**
  * **Type:** Frontend Development
  * **Repository Area:** `DEV/frontend/src/components/` and `DEV/frontend/src/features/auth/`
  * **Traceability:** `RF-058`, Scenarios 5, 6
  * **Dependencies:** `TASK-AUTH-06`
  * **Description:** Update application header/navbar to observe `useAuthStore`. When unauthenticated, show "Sign In" / "Register" links. When authenticated, show user greeting, role badge, and "Logout" button. Clicking Logout calls `useAuthStore.logout()` and `queryClient.clear()` to purge cached private data, clearing token and redirecting to `/login`.
  * **Completion Condition:** User can trigger logout, observing session clearance and query cache eviction.

- [x] **TASK-AUTH-08: Automated frontend unit and component tests**
  * **Type:** Frontend Testing
  * **Repository Area:** `DEV/frontend/src/features/auth/__tests__/`
  * **Traceability:** `RF-057`, `RF-058`
  * **Dependencies:** `TASK-AUTH-06`, `TASK-AUTH-07`
  * **Description:** Write Vitest + React Testing Library unit tests:
    * `LoginForm_rendersFieldsAndValidatesInput`
    * `LoginForm_submitsCredentialsAndUpdatesStore`
    * `useAuthStore_logout_clearsPersistedTokenAndUser`
    * `authApi_loginUser_handles401ErrorCorrectly`
  * **Completion Condition:** `npm run test:unit -- --coverage` passes with >= 90% coverage.

- [x] **TASK-AUTH-09: End-to-end system validation with Playwright**
  * **Type:** System / E2E Testing
  * **Repository Area:** `DEV/frontend/e2e/`
  * **Traceability:** `RF-057`, `RF-058`, Scenarios 1, 2, 5
  * **Dependencies:** `TASK-AUTH-04`, `TASK-AUTH-07`
  * **Description:** Add Playwright tests against containerized environment:
    * Register a user $\rightarrow$ Logout $\rightarrow$ Login with valid credentials $\rightarrow$ verify authenticated home page.
    * Attempt login with invalid password $\rightarrow$ verify error alert appears.
    * Click logout $\rightarrow$ verify redirection and session clearance.
  * **Completion Condition:** `npx playwright test` passes cleanly in CI/Docker.

---

## 3. Deferred / Out-of-Scope Items

* Multi-Factor Authentication (MFA).
* OAuth2 / Social Login.
* Password reset email flows.
* Refresh token rotation and server-side token blacklists.
