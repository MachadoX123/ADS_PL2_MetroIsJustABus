# Proposal: User Login and Logout (Authentication Session Management)

## 1. Executive Summary

This proposal specifies the implementation of explicit user authentication session management (**Login** and **Logout**) for MetroIsJustABus. While initial registration was established in `1-feat-account-creation`, passengers and operational staff currently lack a mechanism to authenticate into an existing account upon return, or to terminate an active session. 

This change delivers the backend credential verification endpoint (`POST /api/v1/auth/login`), security exception handling (HTTP 401), client-side session persistence and revocation (Zustand + local storage), and user-facing web interface components for logging in and out.

---

## 2. Motivation and Problem Statement

In Milestone 1, the baseline established that passengers must be able to acquire tickets, view their tickets, and control notification preferences. All these capabilities require the system to recognize who the user is:

> *"Passengers should be able to acquire tickets and consult the tickets associated with their account."*  
> — *Technical Description, p. 7*

> *"Passengers may create accounts and subscribe to information relevant to them... Passengers should be able to control their subscriptions and notification preferences."*  
> — *Technical Description, p. 7*

> *"Operational staff require mechanisms for maintaining network and schedule information, managing ticket-related information, and registering and managing disruptions."*  
> — *Technical Description, p. 7*

Without an explicit login workflow:
1. Returning passengers cannot access previously purchased tickets or active subscriptions if their browser cache/storage is cleared or if accessing from a different browser/device.
2. Operational staff cannot authenticate with staff privileges to access administrative capabilities defined in `AS-02`.
3. Users cannot securely terminate their session when using public or shared computers (`RF-058`, `AS-31`).

---

## 3. Scope and Boundaries

### 3.1 In Scope

* **Backend (`DEV/services/core`):**
  * `LoginRequestDto` record validating email format and non-blank password.
  * `LoginResponseDto` record returning JWT token and sanitized `UserSummaryDto`.
  * `POST /api/v1/auth/login` endpoint verifying credentials using BCrypt.
  * `BadCredentialsException` mapped to HTTP 401 Unauthorized with standard API error format `{ "error": { "code": "INVALID_CREDENTIALS", "message": "Invalid email or password" } }`.
  * Integration tests verifying successful and rejected login attempts.
* **Frontend (`DEV/frontend`):**
  * `loginSchema` using Zod for client-side input validation.
  * `loginUser` API client in `authApi.ts`.
  * `useLoginMutation` hook integrated with TanStack Query.
  * `LoginForm` responsive component with accessible feedback.
  * Dedicated `/login` page route and redirection to previous or default page on success.
  * Logout action in application header/navigation clearing Zustand state and `localStorage`.
  * Unit tests (Vitest) and End-to-End tests (Playwright) covering login and logout flows.

### 3.2 Out of Scope (Deferred)

* Password recovery / "Forgot Password" email workflow (deferred to future maintenance).
* OAuth2 / Social Identity Providers (Google, GitHub) login.
* Refresh tokens and token blacklisting / revocation lists (standard stateless JWT 24h validity retained per `AS-19` / Milestone 1).
* Multi-Factor Authentication (MFA / 2FA).
* Separate backoffice web application (staff uses the unified web app via RBAC per `AS-02`).

---

## 4. Traceability Matrix

| Requirement ID | Description | Source / Rationale | Priority | Target Component |
|---|---|---|:---:|---|
| **RF-057** | Passenger and staff login with email and password | Decisão de equipa (`AS-31`, `AS-19`) derivada de *Technical Description p. 7* | **Must** | Core Service / Web App |
| **RF-058** | User logout terminating active session | Decisão de equipa (`AS-31`, `AS-19`) para segurança de sessão | **Must** | Web App / Core Service |
| **RF-016** | System authentication of users | *Technical Description p. 7* [AS-02] | **Must** | Core Service |
| **RF-017** | Role-based access control (RBAC: passenger vs. staff) | *Technical Description p. 7* [AS-02] | **Must** | Core Service / Web App |
| **RNF-009** | Security: hashed passwords (BCrypt), JWT, no credential leaks | *Deployment and Infrastructure p. 10* [AS-26] | **Must** | Core Service / Web App |
| **RNF-012** | Usability: accessible, responsive authentication interfaces | *Application and Architecture p. 8* [AS-26] | **Should** | Web App |

---

## 5. Architectural Alignment & Constraints

1. **API Conventions:** `POST /api/v1/auth/login` adheres strictly to `.ai/steering/conventions.md` and `openspec/config.yaml`.
2. **Security & Timing Protection:** Credential failure returns a generic `"Invalid email or password"` message to avoid account enumeration attacks.
3. **Stateless Scalability:** Authentication remains stateless using HMAC-SHA256 signed JWTs, preserving failure isolation and independent service deployments.
