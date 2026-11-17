# Feature Specification: User Account Creation

**Feature Name:** User Account Creation  
**Directory:** `.ai/sdd/specs/account-creation/requirements.md`  
**SDLC Phase:** PL6 — Part 2: Specification  
**Status:** Initial Specification (Draft for Team Review)

---

## 1. Feature Overview & Scope

The **User Account Creation** feature provides a mechanism for unauthenticated passengers to register an account in the MetroIsJustABus platform. An account is the foundational identity required for personalized and transactional features:

- Purchasing transport tickets and travel passes;
- Checking active tickets and remaining journeys;
- Subscribing to updates on specific lines, stops, or scheduled trips;
- Configuring notification preferences (in-app and email).

Public consultation of the transport network (lines, stops, published timetables, active disruptions) remains accessible to any visitor without creating an account.

---

## 2. Traceability to Project Statement

This feature is grounded in the following requirements from the official project description (`Automated_Software_Development_Project_Complete.v1.0.pdf`) and the project requirements baseline (`REQ/REQUISITOS.md`):

| Source Document          | Section / ID          | Project Statement Quote / Requirement                                                                           |
| ------------------------ | --------------------- | --------------------------------------------------------------------------------------------------------------- |
| Project Statement (p. 7) | Technical Description | _"Passengers may create accounts and subscribe to information relevant to them."_                               |
| Project Statement (p. 7) | Technical Description | _"Passengers should be able to acquire tickets and consult the tickets associated with their account."_         |
| Project Statement (p. 7) | Technical Description | _"Passengers should be able to control their subscriptions and notification preferences."_                      |
| Project Statement (p. 7) | Technical Description | _"Passengers should be able to consult the network, lines, stops, schedules, and scheduled trips."_             |
| `REQUISITOS.md`          | `RF-015`              | O passageiro deve poder criar uma conta.                                                                        |
| `REQUISITOS.md`          | `RF-016`              | O sistema deve autenticar utilizadores (passageiros e staff).                                                   |
| `REQUISITOS.md`          | `RF-017`              | O acesso deve ser controlado por papéis (RBAC): passageiro vs. staff.                                           |
| `REQUISITOS.md`          | `RNF-009`             | Segurança: Autenticação, senhas armazenadas com hash e comunicação protegida.                                   |
| `REQUISITOS.md`          | `AS-19`               | A consulta da rede e horários não exige conta; compra de bilhetes e subscrições exigem autenticação.            |
| `REQUISITOS.md`          | `AS-02`               | A autenticação é unificada na web app com controlo de acessos baseado em papéis (RBAC) para passageiro e staff. |

---

## 3. User Stories

### US-ACC-01: Passenger Registration

**As an** unauthenticated passenger,  
**I want to** create a personal account using my email, password, and name,  
**So that I can** purchase tickets, view my travel history, and manage alerts for lines and stops.

### US-ACC-02: Public Browsing Independence

**As an** unregistered visitor,  
**I want to** browse the transit network, lines, stops, and schedules freely,  
**So that I can** plan my journey without being forced to create an account.

---

## 4. Functional Requirements

| ID             | Requirement Description                                                                                                                                                                                                       | Priority |
| -------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------- |
| **REQ-ACC-01** | The system shall provide an endpoint allowing unauthenticated users to register by providing `email`, `password`, and optional `name`.                                                                                        | **Must** |
| **REQ-ACC-02** | The system shall enforce global email uniqueness. If a registration request contains an email that already exists (case-insensitive), the system shall reject it with HTTP `409 Conflict`.                                    | **Must** |
| **REQ-ACC-03** | The system shall validate email format according to standard RFC 5322 rules. Malformed emails shall be rejected with HTTP `400 Bad Request`.                                                                                  | **Must** |
| **REQ-ACC-04** | The system shall require passwords to have a minimum length of 8 characters. Passwords shorter than 8 characters shall be rejected with HTTP `400 Bad Request`.                                                               | **Must** |
| **REQ-ACC-05** | The system shall hash passwords using a secure one-way hashing algorithm (BCrypt with cost factor >= 10) before database persistence. Plaintext passwords must never be stored, logged, or returned.                          | **Must** |
| **REQ-ACC-06** | The registration process shall assign the role `passenger` by default. The public registration API shall reject or ignore any client-supplied role parameters to prevent privilege escalation.                                | **Must** |
| **REQ-ACC-07** | Upon successful registration, the system shall return HTTP `201 Created` with the created user profile (excluding password hash) and a signed JWT authentication token (with 24 hours of validity) for immediate session use. | **Must** |
| **REQ-ACC-08** | Consultation of transport lines, stops, published schedules, and active disruptions shall remain accessible to unauthenticated clients.                                                                                       | **Must** |
| **REQ-ACC-09** | The system must normalize the e-mail address before validation and persistency, trimming the text and converting all the characters to lowercase                                                                              | **Must** |

---

## 5. Relevant Constraints & Conventions

1. **API Conventions (`.ai/steering/conventions.md`):**
   - Route path: `POST /api/v1/auth/register`
   - Standardized error format on validation or business rule failures:
     ```json
     {
       "error": {
         "code": "EMAIL_ALREADY_EXISTS",
         "message": "Unable to register with this email. If you already have an account, please try signing in."
       }
     }
     ```
   - HTTP Status codes: `400` (Validation), `409` (Conflict / duplicate email), `201` (Created).

2. **Database Conventions (`.ai/steering/conventions.md`):**
   - Table name: `users` (plural snake_case).
   - Standard fields: `id` (UUID format), `created_at` (timestamp), `updated_at` (timestamp).
   - Email index: Unique case-insensitive index on `email`.

3. **Architecture & Tech Stack (`.ai/steering/tech-stack.md`):**
   - **Backend:** Core Service implemented in Java 21 (Spring Boot 3) with Spring Data JPA and Spring Security.
   - **Database:** PostgreSQL (`core_db`).
   - **Frontend:** React 19 + TypeScript (Vite) with client-side form validation.
   - **Ingress:** API Gateway (Nginx) routing `/api/v1/auth/*` to the Core Service container.

4. **Scope Principles (`.ai/steering/principles.md`):**
   - _"If you are uncertain whether something is in scope, it is not."_
   - Social logins (OAuth2 via Google, Apple) and email verification confirmation links are **out of scope** for the MVP.
   - Password reset/recovery flows are **out of scope** for the initial milestone.

5. **Name Input Restraint:**
   - If provided, the name field must not exceed 100 characters and must be sanitized against script/SQL injections.

---

## 6. Verifiable Acceptance Scenarios (Gherkin)

### Scenario 1: Successful passenger account registration

```gherkin
Scenario: Unauthenticated visitor registers a valid account
  Given no account exists with email "carlos.mendes@example.com"
  When the visitor sends a POST request to "/api/v1/auth/register" with:
    """
    {
      "email": "carlos.mendes@example.com",
      "password": "Password123",
      "name": "Carlos Mendes"
    }
    """
  Then the response status code is 201
  And the response body contains a field "user.id" matching valid UUID format
  And the response body contains "user.email" equal to "carlos.mendes@example.com"
  And the response body contains "user.role" equal to "passenger"
  And the response body contains a non-empty string "token"
  And the response body does not contain "password" or "password_hash"
```

### Scenario 2: Registration rejected due to duplicate email

```gherkin
Scenario: Visitor attempts to register with an already registered email
  Given an existing account with email "carlos.mendes@example.com"
  When a visitor sends a POST request to "/api/v1/auth/register" with:
    """
    {
      "email": "CARLOS.MENDES@example.com",
      "password": "DifferentPassword456"
    }
    """
  Then the response status code is 409
  And the response body matches:
    """
    {
      "error": {
        "code": "EMAIL_ALREADY_EXISTS",
        "message": "Unable to register with this email. If you already have an account, please try signing in."
      }
    }
    """
```

### Scenario 3: Registration rejected due to short password

```gherkin
Scenario: Visitor supplies a password with fewer than 8 characters
  When a visitor sends a POST request to "/api/v1/auth/register" with:
    """
    {
      "email": "novo@example.com",
      "password": "short"
    }
    """
  Then the response status code is 400
  And the error code is "VALIDATION_ERROR"
  And no user record is created in the database
  And the user receives the following JSON:
  """
    {
        "error": {
            "code": "VALIDATION_ERROR",
            "message": "Password must be at least 8 characters long."
        }
    }
  """
```

### Scenario 4: Registration rejected due to invalid email format

```gherkin
Scenario: Visitor supplies an invalid email string
  When a visitor sends a POST request to "/api/v1/auth/register" with:
    """
    {
      "email": "not-an-email",
      "password": "ValidPassword123"
    }
    """
  Then the response status code is 400
  And the error code is "VALIDATION_ERROR"
```

### Scenario 5: Public access to timetables remains open without credentials

```gherkin
Scenario: Visitor consults lines and schedules without an account
  Given an unauthenticated visitor
  When the visitor sends a GET request to "/api/v1/lines"
  Then the response status code is 200
  And the response contains transit line data
  And no authentication credentials were required
```

---

## 7. Explicit Assumptions and Decisions

- **[DEC-ACC-01] Immediate Activation:** User accounts are active immediately upon creation. No email verification loop is required for the initial MVP.
- **[DEC-ACC-02] Staff Accounts Seeded:** Operational staff accounts cannot be created via the public registration form; staff credentials are pre-seeded in the database via migrations.
- **[DEC-ACC-03] Password Security:** Plaintext passwords are never persisted. Passwords are hashed using BCrypt.
- **[DEC-ACC-04] Default Role:** All public registrations strictly assign `role: passenger`.

---

## 8. Open Questions

1. _Account Deletion / GDPR:_ If a user requests account deletion, will soft-delete (`deleted_at`) be applied to preserve historical ticket validation logs? (Recommendation: Yes, soft-delete per `conventions.md`).
