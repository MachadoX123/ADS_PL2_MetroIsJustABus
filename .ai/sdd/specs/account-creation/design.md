# Technical Design: User Account Creation

**Feature Name:** User Account Creation  
**Directory:** `.ai/sdd/specs/account-creation/design.md`  
**SDLC Phase:** PL6 — Part 3: Preliminary Design  
**Status:** Initial Design (Draft for Team Review)  

---

## 1. Main Components & Responsibilities

The feature spans three physical layers aligned with [`.ai/steering/tech-stack.md`](file:///c:/Users/ricar/Desktop/ADS_PL2_MetroIsJustABus/.ai/steering/tech-stack.md):

```mermaid
flowchart TD
    subgraph CLIENT["Client Layer"]
        SPA["React 19 + TypeScript (Vite SPA)<br/>Registration Form & Client Validation"]
    end

    subgraph INGRESS["Reverse Proxy / Gateway"]
        GW["API Gateway (Nginx)<br/>Routes /api/v1/auth/*"]
    end

    subgraph CORE_SERVICE["Core Service — Java 21 (Spring Boot 3)"]
        CTRL["AuthController<br/>POST /api/v1/auth/register"]
        SVC["AuthService<br/>Normalization, Hashing & Token Generation"]
        SEC["Security & JwtTokenProvider<br/>BCrypt (cost 12) & JWT Signing"]
        REPO["UserRepository<br/>Spring Data JPA"]
    end

    subgraph PERSISTENCE["Database Layer"]
        DB[("PostgreSQL 16 (core_db)<br/>users table")]
    end

    SPA -->|HTTP POST| GW
    GW -->|Proxy Pass| CTRL
    CTRL --> SVC
    SVC --> SEC
    SVC --> REPO
    REPO --> DB
```

| Component | Responsibility | Tech Stack |
|---|---|---|
| **Web App (Frontend)** | Renders the `/register` view, executes client-side form validation, sends the registration payload, and stores the received JWT in client state (`useAuthStore`). | React 19, TypeScript, Tailwind CSS, shadcn/ui, Zustand |
| **API Gateway (Nginx)** | Acts as reverse proxy on port 80/443; routes `/api/v1/auth/*` requests to the Core Service container, handles CORS headers, and terminates SSL. | Nginx 1.27 Alpine |
| **Core Service (Backend)** | Validates input DTOs, enforces email normalization (trim/lowercase), executes password hashing, persists the new user, and signs the JWT session token. | Java 21, Spring Boot 3.3+, Spring Security, Spring Data JPA |
| **Database (`core_db`)** | Stores the `users` table with database-level uniqueness constraints and timestamps. | PostgreSQL 16 |

---

## 2. Relevant Domain Entities & Data Structures

### 2.1 Database Schema (PostgreSQL `core_db`)
In accordance with [`.ai/steering/conventions.md`](file:///c:/Users/ricar/Desktop/ADS_PL2_MetroIsJustABus/.ai/steering/conventions.md):
- Plural snake_case table name: `users`
- Standard columns: `id` (UUID), `created_at`, `updated_at`
- Unique case-insensitive index on `email`.

```sql
-- Flyway Migration: V1__create_users_table.sql
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    name VARCHAR(100),
    role VARCHAR(30) NOT NULL DEFAULT 'passenger',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX idx_users_email_unique ON users(LOWER(email));
```

### 2.2 Backend Domain Entity (Java / JPA)
```java
package com.metroisjustabus.core.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(length = 100)
    private String name;

    @Column(nullable = false, length = 30)
    private String role; // "passenger" | "staff"

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    // Constructors, Getters, Setters
}
```

### 2.3 Data Transfer Objects (DTOs)
```java
// RegisterRequestDto.java
public record RegisterRequestDto(
    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email address format")
    String email,

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters long")
    String password,

    @Size(max = 100, message = "Name must not exceed 100 characters")
    String name
) {}

// RegisterResponseDto.java
public record RegisterResponseDto(
    UserSummaryDto user,
    String token
) {}

// UserSummaryDto.java (Excludes password_hash)
public record UserSummaryDto(
    UUID id,
    String email,
    String name,
    String role,
    Instant createdAt
) {}
```

---

## 3. Interfaces & Component Interactions

### Route: `POST /api/v1/auth/register`

- **Request Headers:** `Content-Type: application/json`
- **Request Payload:**
  ```json
  {
    "email": "carlos.mendes@example.com",
    "password": "Password123",
    "name": "Carlos Mendes"
  }
  ```

- **Success Response (`201 Created`):**
  ```json
  {
    "user": {
      "id": "a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11",
      "email": "carlos.mendes@example.com",
      "name": "Carlos Mendes",
      "role": "passenger",
      "createdAt": "2026-10-27T16:20:00Z"
    },
    "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
  }
  ```

- **Duplicate Email Conflict (`409 Conflict`):**
  ```json
  {
    "error": {
      "code": "EMAIL_ALREADY_EXISTS",
      "message": "Unable to register with this email. If you already have an account, please try signing in."
    }
  }
  ```

- **Validation Failure (`400 Bad Request`):**
  ```json
  {
    "error": {
      "code": "VALIDATION_ERROR",
      "message": "Password must be at least 8 characters long."
    }
  }
  ```

---

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor Passenger as Unauthenticated Passenger
    participant WebApp as React Frontend
    participant Gateway as Nginx (API Gateway)
    participant Core as Core Service (Spring Boot)
    participant DB as PostgreSQL (core_db)

    Passenger->>WebApp: Inputs email, password, and name
    WebApp->>WebApp: Client-side validation (email format, password >= 8 chars)
    WebApp->>Gateway: POST /api/v1/auth/register
    Gateway->>Core: Proxies to http://core-service:8080/api/v1/auth/register
    Core->>Core: Validate Jakarta annotations (@Valid DTO)

    alt Validation Fails (e.g., password < 8 chars)
        Core-->>Gateway: 400 Bad Request { error: { code: "VALIDATION_ERROR", ... } }
        Gateway-->>WebApp: 400 Bad Request
        WebApp-->>Passenger: Highlights input errors inline
    else Validation Passes
        Core->>Core: Normalize email: trim() + toLowerCase()
        Core->>DB: SELECT id FROM users WHERE LOWER(email) = LOWER(:email)
        alt Email Already Registered
            DB-->>Core: Record found
            Core-->>Gateway: 409 Conflict { error: { code: "EMAIL_ALREADY_EXISTS", ... } }
            Gateway-->>WebApp: 409 Conflict
            WebApp-->>Passenger: Displays "Unable to register with this email. If you already have an account, please try signing in."
        else Email is Available
            Core->>Core: Hash password with BCrypt (cost factor 12)
            Core->>Core: Generate UUID for user id (or DB default gen_random_uuid())
            Core->>DB: INSERT INTO users (id, email, password_hash, name, role, ...)
            DB-->>Core: Commit successful
            Core->>Core: Generate signed JWT (sub: id, role: "passenger", exp: 24h)
            Core-->>Gateway: 201 Created { user, token }
            Gateway-->>WebApp: 201 Created { user, token }
            WebApp->>WebApp: Store JWT in Zustand store & set auth state
            WebApp-->>Passenger: Redirects to dashboard / ticket catalog
        end
    end
```

---

## 5. Important Design Decisions, Alternatives & Assumptions

| Decision / Alternative | Selected Option | Justification |
|---|---|---|
| **ID Generation Strategy** | Native PostgreSQL UUID (`gen_random_uuid()` & JPA `GenerationType.UUID`) | Replaced initial CUID proposal. Eliminates third-party generator dependencies, avoids `VARCHAR(32)` overhead, provides standard 128-bit storage, and integrates natively with Hibernate and PostgreSQL 16. |
| **Password Upper Bound** | Maximum 128 characters (`@Size(min = 8, max = 128)`) | Mitigates Denial-of-Service (DoS) CPU exhaustion attacks against BCrypt (which operates up to 72 bytes) while giving passengers ample password length. |
| **Authentication Authority** | Core Service as Identity Provider | Centralizes user identity in `core_db`. Downstream services (Ticketing, Notifications) decode the stateless JWT token without making synchronous HTTP calls back to Core on every request. |
| **Password Hashing** | BCrypt (work factor 12) | Native, robust support in Spring Security (`BCryptPasswordEncoder`). Computationally expensive enough to resist brute-force/dictionary attacks. |
| **Immediate Session Token** | Issue JWT directly upon 201 Created | Eliminates the need for the frontend to perform a redundant secondary `POST /login` immediately after registration. |
| **Dedicated Identity Service vs. Core** | Embedded in Core Service | Having an extra 5th microservice just for auth introduces unnecessary network hops and container overhead for the scope of the project. |
| **Role Assignment** | Hardcoded to `passenger` | Prevents privilege escalation. Staff credentials must be seeded directly into the database. |
| **Unresolved / Deferred Decisions** | Password Reset & Email Verification | Intentionally out of scope for the MVP per `.ai/steering/principles.md`. |

---

## 6. Failure Handling, Security & Consistency Considerations

1. **Security & Privacy (RNF-009):**
   - **Zero Plaintext Leakage:** Passwords are never logged, stored in plaintext, or serialized in HTTP response DTOs (`UserSummaryDto` explicitly omits `passwordHash`).
   - **Token Integrity:** JWT tokens are signed using HMAC-SHA256 with an injected environment secret (`JWT_SECRET`). Tokens expire strictly after **24 hours**.
   - **Input Sanitization:** The `name` field is constrained to 100 characters and email is lowercased/trimmed, preventing cross-site scripting (XSS) and injection attempts.

2. **Concurrency & Race Conditions:**
   - In the event of two concurrent registration requests with the same email, the database unique index `idx_users_email_unique` acts as the source of truth. The second insert fails with `DataIntegrityViolationException`, which the `@ControllerAdvice` maps to HTTP `409 Conflict`.

3. **Fault Tolerance & Graceful Degradation (RNF-003):**
   - If PostgreSQL is temporarily unreachable, Spring Boot's global exception handler returns HTTP `503 Service Unavailable`.
   - Public network and timetable endpoints (`/api/v1/lines`, `/api/v1/schedules`) run in separate transactional read queries and do not require user account tables.

