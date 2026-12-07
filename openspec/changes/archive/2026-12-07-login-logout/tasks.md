# Implementation Tasks: User Login, Logout and Session Invalidation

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

    T10["TASK-AUTH-10: Flyway Migration & User Entity Update<br/>(V2__add_token_version_to_users, User.tokenVersion)"]
    T11["TASK-AUTH-11: Token Version Claim & Validation Filter<br/>(JwtTokenProvider 'ver', JwtAuthenticationFilter)"]
    T12["TASK-AUTH-12: Server-Side Logout Endpoint<br/>(POST /api/v1/auth/logout, AuthService.logout)"]
    T13["TASK-AUTH-13: Backend Integration Tests for Invalidation<br/>(Logout version increment & token replay rejection)"]
    T14["TASK-AUTH-14: Frontend LocalStorage Sanitization<br/>(useAuthStore token-only persistence & JWT decoding)"]
    T15["TASK-AUTH-15: Frontend Navbar & Logout API Integration<br/>(Role badge for staff only, call logout API)"]
    T16["TASK-AUTH-16: Automated E2E Replay Prevention Tests<br/>(Playwright token replay rejection after logout)"]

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

    T10 --> T11
    T11 --> T12
    T12 --> T13
    T14 --> T15
    T13 --> T16
    T15 --> T16
```

---

## 2. Actionable Task Breakdown

### Baseline Login / Logout Implementation (Completed)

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

### Session Invalidation & LocalStorage Sanitization Enhancement (Completed)

- [x] **TASK-AUTH-10: Flyway migration V2__add_token_version_to_users and User entity update**
  * **Type:** Database & Backend Development
  * **Repository Area:** `DEV/services/core/src/main/resources/db/migration/` and `DEV/services/core/src/main/java/com/metroisjustabus/core/domain/User.java`
  * **Traceability:** `RF-058`, `AS-31`
  * **Dependencies:** None
  * **Description:** Create migration `V2__add_token_version_to_users.sql` adding column `token_version INT NOT NULL DEFAULT 1`. Update `User.java` domain entity to map `token_version` with default value 1, getter, and setter. Update constructors and builder accordingly.
  * **Completion Condition:** Flyway migration applies successfully in PostgreSQL container; entity tests in `UserTest` pass.

- [x] **TASK-AUTH-11: Token version claim in JwtTokenProvider and server-side token validation**
  * **Type:** Backend Security Development
  * **Repository Area:** `DEV/services/core/src/main/java/com/metroisjustabus/core/security/`
  * **Traceability:** `RF-058`, `RNF-009`
  * **Dependencies:** `TASK-AUTH-10`
  * **Description:** Update `JwtTokenProvider.generateToken(User user)` to include claim `"ver": user.getTokenVersion()`. Implement `getTokenVersion(String token)`. Implement `JwtAuthenticationFilter` (or integrate in security chain) validating that token claim `ver` matches `user.getTokenVersion()` loaded from DB. If mismatched or revoked, respond with HTTP 401 Unauthorized and standard error code `"INVALID_TOKEN"`.
  * **Completion Condition:** Unit tests in `JwtTokenProviderTest` and `JwtAuthenticationFilterTest` pass verifying version inclusion and rejection of stale version claims.

- [x] **TASK-AUTH-12: Expose POST /api/v1/auth/logout endpoint and implement AuthService.logout**
  * **Type:** Backend Development
  * **Repository Area:** `DEV/services/core/src/main/java/com/metroisjustabus/core/controller/` and `DEV/services/core/src/main/java/com/metroisjustabus/core/service/`
  * **Traceability:** `RF-058`, `AS-31`
  * **Dependencies:** `TASK-AUTH-11`
  * **Description:** In `AuthService`, implement `logout(UUID userId)` which increments `tokenVersion` on the User entity and saves it. In `AuthController`, expose `@PostMapping("/logout")` requiring authentication (Bearer token) and returning HTTP 200 OK with `{ "message": "Successfully logged out" }`. Update `SecurityConfig` to protect `/api/v1/auth/logout`.
  * **Completion Condition:** Calling `POST /api/v1/auth/logout` with valid token returns 200 OK and increments `token_version` in the database.

- [x] **TASK-AUTH-13: Backend integration tests for logout and token replay rejection**
  * **Type:** Backend Integration Testing
  * **Repository Area:** `DEV/services/core/src/test/java/com/metroisjustabus/core/auth/`
  * **Traceability:** `RF-058`, `RNF-009`
  * **Dependencies:** `TASK-AUTH-12`
  * **Description:** Add MockMvc + Testcontainers integration tests following `Method_Scenario_ExpectedResult`:
    * `logout_authenticatedUser_incrementsTokenVersionAndReturns200`
    * `authenticatedEndpoint_replayingRevokedTokenAfterLogout_returns401InvalidToken`
    * `logout_withoutToken_returns401Unauthorized`
  * **Completion Condition:** All tests pass against PostgreSQL Testcontainer.

- [x] **TASK-AUTH-14: Refactor useAuthStore to persist exclusively the token and decode profile**
  * **Type:** Frontend Development & API Integration
  * **Repository Area:** `DEV/frontend/src/features/auth/useAuthStore.ts`, `DEV/frontend/src/App.tsx`, and `DEV/services/core/src/main/java/com/metroisjustabus/core/controller/AuthController.java`
  * **Traceability:** `RF-058`, `RNF-009`
  * **Dependencies:** None
  * **Description:** Refactor `useAuthStore.ts` with `partialize: (state) => ({ token: state.token })`. Add in-memory profile decoding from JWT payload (extracting `id`, `name`, `email`, `role`). Expose `GET /api/v1/auth/me` in `AuthController` and add active session revalidation on startup in `App.tsx` via `validateSession()` so that revoked tokens replayed on page reload (F5) are instantly rejected with 401 and cleared from client storage.
  * **Completion Condition:** Unit tests in `useAuthStore.test.ts` verify that only `{ token }` is written to `localStorage['auth-storage']`, and user profile is hydrated in memory; replaying a revoked token on reload automatically triggers session clearance.

- [x] **TASK-AUTH-15: Update Navbar role badge visibility and integrate logout API call**
  * **Type:** Frontend Development
  * **Repository Area:** `DEV/frontend/src/components/Navbar.tsx` and `DEV/frontend/src/features/auth/authApi.ts`
  * **Traceability:** `RF-058`, `RNF-012`
  * **Dependencies:** `TASK-AUTH-14`
  * **Description:** Add `logoutUser(): Promise<void>` in `authApi.ts` invoking `POST /api/v1/auth/logout`. In `Navbar.tsx`, call `logoutUser()` before `logout()` in a try/finally block so storage is cleared even if network fails. Conditionally display role badge only when `user.role === 'staff'`.
  * **Completion Condition:** Unit tests in `Navbar.test.tsx` verify staff badge renders while passenger badge is hidden; clicking logout calls `authApi.logoutUser`.

- [x] **TASK-AUTH-16: End-to-end Playwright tests for token invalidation and replay protection**
  * **Type:** System / E2E Testing
  * **Repository Area:** `DEV/frontend/e2e/`
  * **Traceability:** `RF-058`, `RNF-009`
  * **Dependencies:** `TASK-AUTH-13`, `TASK-AUTH-15`
  * **Description:** Add Playwright automated test simulating the post-logout token replay scenario:
    1. Register/Login user and obtain session token.
    2. Click "Sign out" (triggers server logout).
    3. Manually re-insert the copied token into `localStorage['auth-storage']`.
    4. Reload page (F5) and attempt an authenticated action.
    5. Verify request fails with 401 and UI redirects back to `/login` with clean unauthenticated state.
  * **Completion Condition:** `npx playwright test` passes cleanly.

---

## 3. Deferred / Out-of-Scope Items

* Multi-Factor Authentication (MFA / 2FA).
* OAuth2 / Social Login.
* Password reset email flows.
* Distributed Redis token blacklist (superfluous due to $O(1)$ token versioning).
