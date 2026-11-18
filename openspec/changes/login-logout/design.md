# Technical Design: User Login, Logout & Session Invalidation

## 1. Component Architecture & Responsibilities

The authentication and session management architecture spans the frontend Single-Page Application, API Gateway, and the Core Backend Service:

```
[ Frontend: React 19 + Vite ]  <--- HTTPS / REST --->  [ Gateway: Nginx ]  <--- HTTP --->  [ Core Backend: Spring Boot 3 ]
   (Zustand + React Query)                              (/api/v1/auth/)                      (PostgreSQL 16 via Flyway)
```

1. **Frontend (`DEV/frontend`):**
   * **`LoginForm` (`src/features/auth/LoginForm.tsx`):** Responsive email/password inputs with client validation using React Hook Form + Zod, displaying server-originating errors dynamically.
   * **`loginSchema` (`src/features/auth/loginSchema.ts`):** Enforces email format and non-empty password (ceiling 128 characters).
   * **`authApi` (`src/features/auth/authApi.ts`):** Exposes `loginUser(LoginRequest)` and `logoutUser(): Promise<void>`.
   * **`useAuthStore` (`src/features/auth/useAuthStore.ts`):** Zustand state store. Sanitized to persist **exclusively the JWT token** (`partialize: (state) => ({ token: state.token })`). Rehydrates user identity (`id`, `name`, `email`, `role`) directly from decoded JWT payload in memory.
   * **`Navbar` (`src/components/Navbar.tsx`):** Renders public navigation or authenticated greeting. Displays role badge **strictly for staff** (`role === 'staff'`); triggers server logout and purges query cache on sign out.

2. **Backend (`DEV/services/core`):**
   * **`AuthController` (`controller/AuthController.java`):** Exposes `POST /api/v1/auth/login` (public) and `POST /api/v1/auth/logout` (authenticated).
   * **`AuthService` (`service/AuthService.java`):** Verifies BCrypt hash on login, issues JWT with user claims and `token_version`. On logout, increments the user's `token_version` in PostgreSQL, revoking all existing tokens for that user.
   * **`JwtTokenProvider` (`security/JwtTokenProvider.java`):** Generates and parses HMAC-SHA256 tokens including claim `"ver"`.
   * **`JwtAuthenticationFilter` (`security/JwtAuthenticationFilter.java`):** Intercepts requests, validates token signature and checks that claim `ver == user.getTokenVersion()`. If mismatched or revoked, aborts with HTTP 401 Unauthorized (`"INVALID_TOKEN"`).
   * **`GlobalExceptionHandler` (`exception/GlobalExceptionHandler.java`):** Standardizes error payloads to `{ "error": { "code": "...", "message": "..." } }`.

---

## 2. Database Schema & Domain Entities

### 2.1 Database Migrations (Flyway)

Baseline schema was established in `V1__create_users_table.sql`. To support server-side token invalidation, migration `V2__add_token_version_to_users.sql` is added:

```sql
-- Flyway Migration: V2__add_token_version_to_users.sql
ALTER TABLE users ADD COLUMN token_version INT NOT NULL DEFAULT 1;
```

### 2.2 Domain Entity (`User.java`)

```java
@Entity
@Table(name = "users")
public class User {
    // ... id, email, passwordHash, name, role, createdAt, updatedAt ...

    @Column(name = "token_version", nullable = false)
    private int tokenVersion = 1;

    public int getTokenVersion() {
        return tokenVersion;
    }

    public void setTokenVersion(int tokenVersion) {
        this.tokenVersion = tokenVersion;
    }
}
```

### 2.3 Data Transfer Objects (DTOs)

```java
public record LoginRequestDto(
    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    String email,

    @NotBlank(message = "Password is required")
    @Size(max = 128, message = "Password must not exceed 128 characters")
    String password
) {}

public record LoginResponseDto(
    String token,
    UserSummaryDto user
) {}

public record LogoutResponseDto(
    String message
) {}
```

---

## 3. Interfaces & REST Contracts

### 3.1 Endpoint: `POST /api/v1/auth/login`

* **Public:** Yes
* **Request:**
  ```json
  {
    "email": "passenger@example.com",
    "password": "SecurePassword123!"
  }
  ```
* **Success (HTTP 200 OK):**
  ```json
  {
    "token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJmMDQ5ODgyZS0xMjM0LTQ2N2EtOWEwYi1iN2ExY2QxZDEwMTAiLCJlbWFpbCI6InBhc3NlbmdlckBleGFtcGxlLmNvbSIsInJvbGUiOiJwYXNzZW5nZXIiLCJ2ZXIiOjEsImlhdCI6MTc2MzQwMTYwMCwiZXhwIjoxNzYzNDg4MDAwfQ.abcdef...",
    "user": {
      "id": "f049882e-1234-467a-9a0b-b7a1cd1d1010",
      "name": "Jane Doe",
      "email": "passenger@example.com",
      "role": "passenger",
      "createdAt": "2026-11-17T17:00:00Z"
    }
  }
  ```
* **Invalid Credentials (HTTP 401 Unauthorized):**
  ```json
  {
    "error": {
      "code": "INVALID_CREDENTIALS",
      "message": "Invalid email or password"
    }
  }
  ```

### 3.2 Endpoint: `POST /api/v1/auth/logout`

* **Public:** No (Requires `Authorization: Bearer <token>`)
* **Success (HTTP 200 OK):**
  ```json
  {
    "message": "Successfully logged out"
  }
  ```
* **Revoked / Stale Token (HTTP 401 Unauthorized):**
  ```json
  {
    "error": {
      "code": "INVALID_TOKEN",
      "message": "Token has been revoked or expired"
    }
  }
  ```

### 3.3 Endpoint: `GET /api/v1/auth/me`

* **Public:** No (Requires `Authorization: Bearer <token>`)
* **Purpose:** Lightweight session re-validation endpoint used by frontend on initial boot / page reload (F5) to detect server-side revoked tokens and purge stale localStorage immediately.
* **Success (HTTP 200 OK):**
  ```json
  {
    "id": "f049882e-1234-467a-9a0b-b7a1cd1d1010",
    "name": "Jane Doe",
    "email": "passenger@example.com",
    "role": "passenger",
    "createdAt": "2026-11-17T17:00:00Z"
  }
  ```
* **Revoked / Stale Token (HTTP 401 Unauthorized):**
  ```json
  {
    "error": {
      "code": "INVALID_TOKEN",
      "message": "Token has been revoked or expired"
    }
  }
  ```

---

## 4. Server-Side Token Invalidation & Client Sanitization Mechanics

### 4.1 Token Versioning (`token_version`) Strategy
1. **Issuance:** Every issued JWT contains a private claim `"ver"` set to the user's current database `token_version` (integer starting at 1).
2. **Validation:** On each protected endpoint call, the backend verifies that the token's `"ver"` matches the database `token_version`.
3. **Revocation (Logout):** When the user triggers logout, `POST /api/v1/auth/logout` increments `token_version = token_version + 1` in PostgreSQL.
4. **Immediate Invalidation:** Any token minted prior to the logout carries `ver < current_version` and is instantly rejected with HTTP 401 Unauthorized (`INVALID_TOKEN`).
5. **Efficiency:** Operates with $O(1)$ database lookup overhead without requiring distributed Redis caching or unbounded blacklist memory tables.

### 4.2 Frontend LocalStorage Sanitization
1. **Isolated Persistence:** `useAuthStore` configures `partialize: (state) => ({ token: state.token })`. Only the opaque JWT token is saved to browser storage.
2. **Elimination of Plaintext State:** Plaintext `role: "passenger"` and `isAuthenticated: true` are completely excluded from `localStorage`, preventing client-side role forgery or tampering.
3. **In-Memory Hydration:** When rehydrating on page reload (F5), the frontend decodes claims (`id`, `name`, `email`, `role`, `exp`) directly from the token payload. If the token is missing or expired, storage is purged and state resets to unauthenticated.
4. **Conditional Role Presentation:** Ordinary passengers do not require role identification. The navigation bar inspects `user.role === 'staff'` to conditionally render administrative badges.

---

## 5. Sequence Diagrams

### 5.1 Login Sequence

```mermaid
sequenceDiagram
    autonumber
    actor User as Passenger / Staff
    participant Web as Web App (React)
    participant Store as Zustand AuthStore
    participant Core as Core Backend
    participant DB as PostgreSQL

    User->>Web: Submit credentials (email, password)
    Web->>Web: Client validation (Zod)
    Web->>Core: POST /api/v1/auth/login
    Core->>DB: findByEmail(email)
    alt Invalid email or password
        Core-->>Web: 401 Unauthorized { "code": "INVALID_CREDENTIALS" }
        Web-->>User: Display "Invalid email or password"
    else Valid credentials
        Core->>Core: Generate JWT (claims: sub, email, role, ver: user.tokenVersion)
        Core-->>Web: 200 OK { token, user }
        Web->>Store: setAuth(token, user)
        Store->>Store: Persist ONLY { token } to localStorage
        Web-->>User: Navigate to home/dashboard
    end
```

### 5.2 Logout Sequence

```mermaid
sequenceDiagram
    autonumber
    actor User as Authenticated User
    participant Web as Web App (Navbar)
    participant Store as Zustand AuthStore
    participant Query as TanStack QueryClient
    participant Core as Core Backend
    participant DB as PostgreSQL

    User->>Web: Click "Sign out"
    Web->>Core: POST /api/v1/auth/logout (Bearer <token>)
    Core->>DB: UPDATE users SET token_version = token_version + 1 WHERE id = userId
    Core-->>Web: 200 OK { "message": "Successfully logged out" }
    Web->>Store: logout() (Clear token & memory)
    Store->>Store: Clear localStorage['auth-storage']
    Web->>Query: clear() (Evict cached queries)
    Web-->>User: Redirect to /login
```

### 5.3 Token Replay / Post-Logout Attack Mitigation

```mermaid
sequenceDiagram
    autonumber
    actor Attacker as Replay / Stale Client
    participant Web as Web App (F5 refresh)
    participant Core as Core Backend
    participant DB as PostgreSQL

    Attacker->>Web: Manually paste copied token into localStorage & reload
    Web->>Web: Hydrate in-memory token from storage
    Web->>Core: GET /api/v1/auth/me (or protected resource) (Bearer <token>)
    Core->>DB: SELECT token_version FROM users WHERE id = token.sub
    Note over Core,DB: token.ver (1) < DB.token_version (2)
    Core-->>Web: 401 Unauthorized { "code": "INVALID_TOKEN" }
    Web->>Web: Detect 401, purge storage & reset store
    Web-->>Attacker: Redirect to /login (Session terminated)
```

---

## 6. Key Engineering & Design Decisions (Refinements)

1. **Password Length Validation (OWASP & Anti-DoS):**
   * *Login:* Enforces `min: 1` and `max: 128` (prevents BCrypt hashing DoS; does not enforce `min: 8` at login per OWASP Authentication Cheat Sheet).
   * *Registration:* Continues to enforce `min: 8, max: 128`.
2. **Session Termination & Query Cache Eviction:**
   * On logout, `queryClient.clear()` purges in-memory caches, preventing back-button information leakage.
3. **Application Default Route Alignment (`AS-19`):**
   * Root route `/` routes to public line exploration (`/lines`), maintaining open public transport accessibility.
4. **Form Accessibility & UI Integration:**
   * Forms use `noValidate` with explicit `aria-required` and field error announcements.
5. **Error Handling Architecture (Single Source of Truth):**
   * Frontend displays backend error message (`mutation.error.message`) dynamically, eliminating divergent client strings.
6. **User Enumeration Mitigation (`AS-32`):**
   * Duplicate registration message is standardized to `"Unable to register with this email. If you already have an account, please try signing in."`
7. **Server-Side Token Versioning (`token_version`):**
   * Resolves stateless JWT replay risks upon logout by maintaining an integer version in the database and checking it in the security filter chain.
8. **LocalStorage Sanitization:**
   * Only the opaque JWT token is saved to `localStorage`. Role and authentication state are computed dynamically from verified tokens.
9. **UI Role Presentation:**
   * The `"passenger"` role badge is hidden on the Navbar to avoid clutter; only privileged roles (`"staff"`) display a badge.
