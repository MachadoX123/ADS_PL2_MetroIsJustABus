# Technical Design: User Login & Logout

## 1. Component Architecture & Responsibilities

The feature involves two primary architectural components:

```
[ Frontend: React 19 + Vite ]  <--- HTTPS / REST --->  [ Gateway: Nginx ]  <--- HTTP --->  [ Core Backend: Spring Boot 3 ]
       (Zustand + React)                                 (/api/v1/auth/)                           (PostgreSQL 16)
```

1. **Frontend (`DEV/frontend`):**
   * **`LoginForm` (`src/features/auth/LoginForm.tsx`):** Renders responsive email/password fields with client validation using React Hook Form + Zod.
   * **`loginSchema` (`src/features/auth/loginSchema.ts`):** Validates required email format and password non-empty.
   * **`authApi` (`src/features/auth/authApi.ts`):** Exposes `loginUser(LoginRequest)` executing `POST /api/v1/auth/login` and parsing responses/errors.
   * **`useAuthStore` (`src/features/auth/useAuthStore.ts`):** Zustand state store holding `token`, `user`, and `isAuthenticated`. Handles `setAuth(token, user)` on login and `logout()` on session termination.
   * **`Navbar / Header`:** Exposes login link when unauthenticated; displays user name, role badge, and a **Logout** button when authenticated.

2. **Backend (`DEV/services/core`):**
   * **`AuthController` (`controller/AuthController.java`):** Exposes `POST /api/v1/auth/login` accepting `@Valid LoginRequestDto`.
   * **`AuthService` (`service/AuthService.java`):** Looks up user by normalized email, verifies password via `PasswordEncoder.matches()`, generates signed JWT, and returns `LoginResponseDto`.
   * **`GlobalExceptionHandler` (`exception/GlobalExceptionHandler.java`):** Catches `InvalidCredentialsException` and maps to HTTP 401 Unauthorized with standard payload.
   * **`JwtTokenProvider` (`security/JwtTokenProvider.java`):** Reuses existing HS256 JWT generation with 24-hour expiration, including `sub`, `email`, and `role`.

---

## 2. Domain Entities & Data Structures

The existing database table `users` (managed via Flyway migration `V1__create_users_table.sql`) is fully compatible and requires **no schema changes**:

```sql
-- Existing users table schema (PostgreSQL 16)
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'passenger',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### Data Transfer Objects (DTOs)

```java
// Backend DTOs (Records in package com.metroisjustabus.core.dto)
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
```

---

## 3. Interfaces & REST Contracts

### 3.1 Endpoint Contract: `POST /api/v1/auth/login`

* **Request Headers:**
  * `Content-Type: application/json`
  * `Accept: application/json`

* **Request Body:**
  ```json
  {
    "email": "passenger@example.com",
    "password": "SecurePassword123!"
  }
  ```

* **Success Response (HTTP 200 OK):**
  ```json
  {
    "token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJmMDQ5ODgyZS0xMjM0LTQ2N2EtOWEwYi1iN2ExY2QxZDEwMTAiLCJlbWFpbCI6InBhc3NlbmdlckBleGFtcGxlLmNvbSIsInJvbGUiOiJwYXNzZW5nZXIiLCJpYXQiOjE3NjM0MDE2MDAsImV4cCI6MTc2MzQ4ODAwMH0.abcdef123456...",
    "user": {
      "id": "f049882e-1234-467a-9a0b-b7a1cd1d1010",
      "name": "Jane Doe",
      "email": "passenger@example.com",
      "role": "passenger",
      "createdAt": "2026-11-17T17:00:00Z"
    }
  }
  ```

* **Invalid Credentials Response (HTTP 401 Unauthorized):**
  ```json
  {
    "error": {
      "code": "INVALID_CREDENTIALS",
      "message": "Invalid email or password"
    }
  }
  ```

* **Validation Error Response (HTTP 400 Bad Request):**
  ```json
  {
    "error": {
      "code": "VALIDATION_FAILED",
      "message": "Validation failed for request arguments",
      "details": {
        "email": "Invalid email format",
        "password": "Password is required"
      }
    }
  }
  ```

---

## 4. Sequence Diagrams

### 4.1 Login Sequence

```mermaid
sequenceDiagram
    autonumber
    actor User as Passenger / Staff
    participant Web as Web App (React)
    participant Store as Zustand AuthStore
    participant Core as Core Backend (Spring Boot)
    participant DB as PostgreSQL (users)

    User->>Web: Enter email & password, click "Sign In"
    Web->>Web: Client validation via Zod
    Web->>Core: POST /api/v1/auth/login
    Core->>DB: findByEmail(email.toLowerCase().trim())
    alt User not found OR password mismatch
        Core-->>Web: 401 Unauthorized { "code": "INVALID_CREDENTIALS" }
        Web-->>User: Display error "Invalid email or password"
    else Valid credentials
        Core->>Core: Generate signed JWT (24h validity, claims: sub, email, role)
        Core-->>Web: 200 OK { token, user: { id, name, email, role, createdAt } }
        Web->>Store: setAuth(token, user)
        Store->>Store: Persist to localStorage
        Web-->>User: Redirect to dashboard / home view
    end
```

### 4.2 Logout Sequence

```mermaid
sequenceDiagram
    autonumber
    actor User as Authenticated User
    participant Web as Web App (Navbar)
    participant Store as Zustand AuthStore
    participant Query as TanStack QueryClient

    User->>Web: Click "Sign Out" / "Logout"
    Web->>Store: logout()
    Store->>Store: Clear token, user & localStorage
    Web->>Query: clear() (Purge in-memory query cache)
    Web-->>User: Update UI to unauthenticated state & redirect to /login
```

---

## 5. Security & Consistency Considerations

1. **Credential Protection:** Passwords are never logged, printed, or reflected in any DTO response.
2. **Account Enumeration Defense:** Both unknown email and incorrect password return the identical HTTP 401 response with code `"INVALID_CREDENTIALS"` and identical error message.
3. **Email Normalization:** Emails are normalized with `.toLowerCase().trim()` before querying the repository.
4. **Token Security:** Tokens are signed with HMAC-SHA256 using the configured secret key. Expiration is enforced at 24 hours.
5. **Session Revocation:** For stateless JWT pilots, client-side token deletion provides prompt session termination.

---

## 6. Key Engineering & Design Decisions (Refinements)

Through human engineering review and iterative architectural alignment, the following design refinements were established:

1. **Password Length Validation (OWASP & Anti-DoS):**
   * *Login:* Enforces `min: 1` and `max: 128`. We explicitly do NOT enforce `min: 8` at login time (per OWASP Authentication Cheat Sheet) to avoid leaking policy rules or breaking access if registration constraints evolve. The ceiling of 128 characters protects the backend against computationally heavy BCrypt hashing DoS attacks.
   * *Registration:* Continues to enforce `min: 8, max: 128`.
2. **Session Termination & Query Cache Eviction:**
   * On logout, `queryClient.clear()` is called alongside `useAuthStore.logout()`. This immediately purges all in-memory TanStack Query caches, guaranteeing that private passenger data cannot be viewed by subsequent browser history navigation.
3. **Application Default Route Alignment (`AS-19`):**
   * The root route `/` redirects to `/lines` (public timetables and lines consultation) instead of forcing visitors directly onto `/register`. Unauthenticated visitors can consult public transportation networks freely per `AS-19`.
4. **Form Accessibility & UI Integration:**
   * Forms maintain `noValidate` on `<form>` to suppress browser-native popup tooltips while adding `required` and `aria-required="true"` to input elements for assistive technology and screen reader compliance.
5. **Error Handling Architecture (Single Source of Truth):**
   * Both `RegisterForm.tsx` and `LoginForm.tsx` dynamically consume `mutation.error.message` from the backend's standard `ApiErrorResponse` envelope (`{ error: { code, message } }`), with fallback only for unexpected network drops. This avoids fragile hardcoded error strings in the frontend and guarantees centralized error governance at the backend level.
6. **User Enumeration Mitigation (`AS-32`):**
   * Duplicate email registration error message was refined from `"An account with this email address already exists."` to `"Unable to register with this email. If you already have an account, please try signing in."`, balancing anti-enumeration defense with proactive UX guidance.
