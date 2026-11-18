# Proposal: User Login, Logout & Session Invalidation Management

## 1. Executive Summary

This proposal specifies the implementation of comprehensive user authentication and session management (**Login**, **Logout**, and **Server-Side Session Invalidation**) for MetroIsJustABus. While initial registration was established in `1-feat-account-creation`, passengers and operational staff require mechanisms to authenticate into an existing account, securely terminate active sessions, prevent post-logout token reuse, and protect client state against unauthorized role tampering.

This change delivers the credential verification endpoint (`POST /api/v1/auth/login`), server-side token invalidation via user token versioning (`POST /api/v1/auth/logout`), client-side storage sanitization isolating exclusively the JWT token in `localStorage`, dynamic profile hydration, and conditional role indicator presentation.

---

## 2. Motivation and Problem Statement

In Milestone 1, the baseline established that passengers must be able to acquire tickets, view their tickets, and control notification preferences. All these capabilities require the system to recognize who the user is:

> *"Passengers should be able to acquire tickets and consult the tickets associated with their account."*  
> — *Technical Description, p. 7*

> *"Passengers may create accounts and subscribe to information relevant to them... Passengers should be able to control their subscriptions and notification preferences."*  
> — *Technical Description, p. 7*

> *"Operational staff require mechanisms for maintaining network and schedule information, managing ticket-related information, and registering and managing disruptions."*  
> — *Technical Description, p. 7*

Without explicit login and robust session revocation:
1. Returning passengers cannot access previously purchased tickets or active subscriptions across browser sessions.
2. Operational staff cannot authenticate with staff privileges to access administrative capabilities (`AS-02`).
3. Purely stateless JWTs allow post-logout token replay: if a user logs out on a shared machine, a previously copied token pasted back into `localStorage` would rehydrate the session without password verification (`RF-058`, `AS-31`).
4. Storing plaintext `role` and `isAuthenticated` flags in `localStorage` invites client-side state manipulation.

---

## 3. Scope and Boundaries

### 3.1 In Scope

* **Backend (`DEV/services/core`):**
  * `LoginRequestDto` validating email format and non-blank password (max 128 chars).
  * `LoginResponseDto` returning JWT token and sanitized `UserSummaryDto`.
  * `POST /api/v1/auth/login` endpoint verifying credentials using BCrypt.
  * Flyway migration `V2__add_token_version_to_users.sql` adding `token_version INT NOT NULL DEFAULT 1` to `users`.
  * `JwtTokenProvider` embedding private claim `"ver"` matching user's `token_version`.
  * `JwtAuthenticationFilter` verifying token version against PostgreSQL, returning HTTP 401 Unauthorized (`"INVALID_TOKEN"`) on revocation.
  * `POST /api/v1/auth/logout` endpoint incrementing `token_version`, revoking all prior tokens.
  * Integration tests verifying login, logout, and rejection of replayed revoked tokens.
* **Frontend (`DEV/frontend`):**
  * `loginSchema` using Zod for client-side validation.
  * `authApi.ts` exposing `loginUser` and `logoutUser`.
  * `LoginForm` responsive component with dynamic backend error rendering.
  * Sanitized `useAuthStore` persisting **strictly the JWT token** (`partialize: (s) => ({ token: s.token })`), deriving `isAuthenticated` and user profile dynamically from JWT claims.
  * `Navbar` conditionally rendering role badges exclusively for `role === 'staff'`.
  * Unit tests (Vitest) and End-to-End tests (Playwright) covering login, logout, and token replay rejection.

### 3.2 Out of Scope (Deferred)

* Password recovery / "Forgot Password" email workflow.
* OAuth2 / Social Identity Providers.
* Multi-Factor Authentication (MFA / 2FA).
* External distributed cache (Redis) for token revocation (superseded by $O(1)$ database `token_version` tracking).

---

## 4. Traceability Matrix

| Requirement ID | Description | Source / Rationale | Priority | Target Component |
|---|---|---|:---:|---|
| **RF-057** | Passenger and staff login with email and password | Decisão de equipa (`AS-31`, `AS-19`) derivada de *Technical Description p. 7* | **Must** | Core Service / Web App |
| **RF-058** | User session termination and server-side token invalidation | Decisão de equipa (`AS-31`, `AS-19`) para segurança de sessão e logout efetivo | **Must** | Web App / Core Service |
| **RF-016** | System authentication of users | *Technical Description p. 7* [AS-02] | **Must** | Core Service |
| **RF-017** | Role-based access control (RBAC: passenger vs. staff) | *Technical Description p. 7* [AS-02] | **Must** | Core Service / Web App |
| **RNF-009** | Security: hashed passwords (BCrypt), signed JWT with version claim, replay protection | *Deployment and Infrastructure p. 10* [AS-26] | **Must** | Core Service / Web App |
| **RNF-012** | Usability: accessible, responsive authentication interfaces, uncluttered passenger UI | *Application and Architecture p. 8* [AS-26] | **Should** | Web App |

---

## 5. Architectural Alignment & Constraints

1. **Anti-Enumeration Defense:** Credential mismatch returns HTTP 401 with standard `"INVALID_CREDENTIALS"` error.
2. **Server-Side Revocation with O(1) Efficiency:** Incrementing `token_version` on logout invalidates all previously minted tokens instantly without external distributed cache complexity.
3. **Storage Hygiene (SSOT):** `localStorage` stores only the opaque token. Roles and profile data are decoded in-memory, preventing client-side privilege tampering.
4. **Clean Presentation:** The `"passenger"` role badge is hidden on the Navbar, presenting role indicators exclusively for privileged staff.
