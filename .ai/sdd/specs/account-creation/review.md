# Specification Validation & Review: User Account Creation

**Feature Name:** User Account Creation  
**Directory:** `.ai/sdd/specs/account-creation/review.md`  
**SDLC Phase:** PL6 — Part 5: Specification Validation and AI Review  
**Status:** Approved & Validated for Implementation in PL7

---

## 1. Review Findings & Decisions

During the validation of `requirements.md`, `design.md`, and `tasks.md`, the following substantive findings were identified and resolved through joint AI-assisted review and human engineering decisions:

| Finding                                                                                                                                                                                                                                                                     | Identified by (AI/Human) | Decision (accept/reject/defer) | Justification                                                                                                                                                                                           |
| --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------ | ------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Finding 1: Email casing and whitespace vulnerability.**<br/>The initial specification did not enforce trimming or lowercasing. An existing user `user@example.com` could be duplicated by `User@Example.Com` or `user@example.com`, causing duplicate logical identities. | AI Assistant             | **Accept**                     | Added `REQ-ACC-09` requiring trim and lowercase normalization prior to validation and persistence. Added unique index `idx_users_email_unique ON users(LOWER(email))` in `design.md` §2.1.              |
| **Finding 2: Unbounded `name` input field.**<br/>The optional `name` field had no upper character limit, presenting risk of buffer/payload exhaustion or display issues.                                                                                                    | Human Team               | **Accept**                     | Updated `requirements.md` §5.5 and `design.md` §2.3 setting a strict maximum of 100 characters (`@Size(max = 100)`) and database column `VARCHAR(100)`.                                                 |
| **Finding 3: DTO and Exception Handling Traceability in Tasks.**<br/>`TASK-ACC-04` originally referenced `REQ-ACC-09` (normalization, which belongs to service logic) instead of referencing the DTO contracts (`REQ-ACC-01`, `REQ-ACC-03`, `REQ-ACC-04`, `REQ-ACC-07`).    | Human Team               | **Accept**                     | Corrected `tasks.md` `TASK-ACC-04` to trace directly to DTO validation requirements and error envelopes (`Scenario 2`, `Scenario 3`, `Scenario 4`). Moved `REQ-ACC-09` to `TASK-ACC-05` (AuthService).  |
| **Finding 4: Inconsistent Story ID vs Requirement ID in E2E task.**<br/>`TASK-ACC-10` used user story keys (`US-ACC-01`, `US-ACC-02`) breaking uniform requirement traceability across the task list.                                                                       | Human Team               | **Accept**                     | Replaced story keys with formal atomic requirement identifiers `REQ-ACC-01` and `REQ-ACC-08` in `TASK-ACC-10`.                                                                                          |
| **Finding 5: Email verification link & password reset scope creep.**<br/>Email confirmation loops and password recovery were evaluated for inclusion in the initial registration specification.                                                                             | AI & Human               | **Defer**                      | Deferred to post-MVP per `.ai/steering/principles.md` (_"If you are uncertain whether something is in scope, it is not"_). Enforcing email verification would block PL7 testing on SMTP infrastructure. |
| **Finding 6: User Enumeration vs. UX Trade-off on Duplicate Email & Frontend Decoupling.**<br/>The original duplicate message ("An account with this email address already exists.") affirmed the existence of the account in the database, introducing user enumeration exposure under OWASP guidelines. Additionally, the frontend duplicated and hardcoded error strings in `RegisterForm.tsx` rather than dynamically displaying the backend message. | Human Team & AI          | **Accept**                     | Refined backend error message to "Unable to register with this email. If you already have an account, please try signing in.", balancing anti-enumeration defense with user guidance to `/login`. Refactored `RegisterForm.tsx` and `LoginForm.tsx` to dynamically render `mutation.error.message` (Single Source of Truth), eliminating UI-level hardcoding. |

---

## 2. Feature-Level Traceability Matrix

Every requirement is mapped from its project source to the technical design, the implementing tasks, and the observable acceptance criterion:

| Project source or documented assumption                   | Requirement ID | Design element                                                                                      | Task ID                                                                                                                | Acceptance criterion                                                                                             |
| --------------------------------------------------------- | -------------- | --------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------- |
| Project Statement (p. 7) / `RF-015`                       | **REQ-ACC-01** | `design.md` §1 (AuthController), §2.3 (`RegisterRequestDto`), §3 (POST `/api/v1/auth/register`)     | `TASK-ACC-01`, `TASK-ACC-02`, `TASK-ACC-04`, `TASK-ACC-05`, `TASK-ACC-06`, `TASK-ACC-07`, `TASK-ACC-09`, `TASK-ACC-10` | Unauthenticated user submits valid email, password, and name, receiving HTTP `201 Created` with user summary.    |
| Project Statement (p. 7) / `AS-19`                        | **REQ-ACC-02** | `design.md` §2.1 (Index `LOWER(email)`), §4 (Sequence Diagram Step 7), §6 (Race condition handling) | `TASK-ACC-01`, `TASK-ACC-04`, `TASK-ACC-05`, `TASK-ACC-07`, `TASK-ACC-09`, `TASK-ACC-10`                               | Registering an existing email returns HTTP `409 Conflict` and code `EMAIL_ALREADY_EXISTS`.                       |
| Project Statement (p. 7) / `RNF-009`                      | **REQ-ACC-03** | `design.md` §2.3 (`@Email` on `RegisterRequestDto`), §3 (HTTP 400 error schema)                     | `TASK-ACC-04`, `TASK-ACC-07`, `TASK-ACC-09`                                                                            | Submitting malformed email returns HTTP `400 Bad Request` with code `VALIDATION_ERROR`.                          |
| Project Statement (p. 7) / `RNF-009`                      | **REQ-ACC-04** | `design.md` §2.3 (`@Size(min = 8)` on `RegisterRequestDto`), §3 (HTTP 400 error schema)             | `TASK-ACC-04`, `TASK-ACC-07`, `TASK-ACC-09`                                                                            | Submitting password shorter than 8 characters returns HTTP `400 Bad Request` with code `VALIDATION_ERROR`.       |
| Project Statement (p. 7) / `RNF-009`                      | **REQ-ACC-05** | `design.md` §2.1 (`password_hash`), §5 (`BCryptPasswordEncoder(12)`), §6 (Zero plaintext leakage)   | `TASK-ACC-01`, `TASK-ACC-03`, `TASK-ACC-05`, `TASK-ACC-07`                                                             | Passwords hashed with BCrypt before saving; database contains only hashes; responses never return password.      |
| Project Statement (p. 7) / `AS-02`, `RF-017`              | **REQ-ACC-06** | `design.md` §2.1 (`role DEFAULT 'passenger'`), §5 (Hardcoded role assignment in `AuthService`)      | `TASK-ACC-01`, `TASK-ACC-02`, `TASK-ACC-05`                                                                            | Registered account always has `role: "passenger"`; client cannot pass role parameter to gain `staff` privileges. |
| Project Statement (p. 7) / `RF-016, AS-02, tech-stack.md` | **REQ-ACC-07** | `design.md` §2.3 (`RegisterResponseDto`), §3 (JWT token body), §5 (24h token validity)              | `TASK-ACC-03`, `TASK-ACC-04`, `TASK-ACC-05`, `TASK-ACC-06`, `TASK-ACC-07`, `TASK-ACC-08`                               | Successful response includes a signed JWT bearer token valid for 24 hours allowing immediate session usage.      |
| Project Statement (p. 7) / `AS-19`                        | **REQ-ACC-08** | `design.md` §1 (Gateway routing), §5 (Spring Security filter permits `/api/v1/lines`)               | `TASK-ACC-03`, `TASK-ACC-07`, `TASK-ACC-10`                                                                            | Unauthenticated requests to `GET /api/v1/lines` return HTTP `200 OK` without requiring credentials.              |
| `conventions.md` / Team Decision                          | **REQ-ACC-09** | `design.md` §4 (Sequence Diagram Step 6 `trim() + toLowerCase()`)                                   | `TASK-ACC-05`, `TASK-ACC-07`                                                                                           | Email is trimmed and converted to lowercase before duplicate verification and persistence.                       |

---

## 3. Testability Challenge

**Selected Requirement:** `REQ-ACC-02` (Global email uniqueness, case-insensitivity, and duplicate conflict handling)

To verify that the requirement is fully testable and unambiguous without inventing new business rules, three distinct acceptance test scenarios were derived:

### Challenge Scenario A: Exact Duplicate Registration Attempt

```gherkin
Scenario: Registration rejected when submitting identical existing email
  Given an existing user record in "core_db" with email "carlos.mendes@example.com"
  When a client sends POST "/api/v1/auth/register" with body:
    """
    {
      "email": "carlos.mendes@example.com",
      "password": "ValidPassword999",
      "name": "Carlos Duplicate"
    }
    """
  Then the response status is 409 Conflict
  And the response body contains:
    """
    {
      "error": {
        "code": "EMAIL_ALREADY_EXISTS",
        "message": "Unable to register with this email. If you already have an account, please try signing in."
      }
    }
    """
  And the total count of user records with email "carlos.mendes@example.com" remains 1
```

### Challenge Scenario B: Case-Insensitive Duplicate Registration Attempt

```gherkin
Scenario: Registration rejected when submitting existing email in different casing
  Given an existing user record in "core_db" with email "maria.silva@example.com"
  When a client sends POST "/api/v1/auth/register" with body:
    """
    {
      "email": "MARIA.SILVA@EXAMPLE.COM",
      "password": "AnotherValidPassword123"
    }
    """
  Then the response status is 409 Conflict
  And the response body contains:
    """
    {
      "error": {
        "code": "EMAIL_ALREADY_EXISTS",
        "message": "Unable to register with this email. If you already have an account, please try signing in."
      }
    }
    """
  And no second account is created
```

### Challenge Scenario C: Duplicate Registration with Whitespace Padding

```gherkin
Scenario: Registration rejected when submitting existing email with surrounding whitespace
  Given an existing user record in "core_db" with email "ana.costa@example.com"
  When a client sends POST "/api/v1/auth/register" with body:
    """
    {
      "email": "   ana.costa@example.com  ",
      "password": "AnotherValidPassword123"
    }
    """
  Then the response status is 409 Conflict
  And the response body contains:
    """
    {
      "error": {
        "code": "EMAIL_ALREADY_EXISTS",
        "message": "Unable to register with this email. If you already have an account, please try signing in."
      }
    }
    """
  And no duplicate record is created in "core_db"
```

---

## 4. AI-Assisted Engineering Record

- **AI Model / Assistant:** Gemini 3.8 Flash (High) via Antigravity Agent
- **Representative Prompts & Tasks Delegated:**
  1. _Prompt:_ Generate initial feature specification and user stories based on `feature-pl6.md` and project statement.
  2. _Prompt:_ Create preliminary technical design covering architecture layers, database schema, DTOs, sequence diagrams, and failure modes.
  3. _Prompt:_ Decompose specification and design into implementation and validation tasks for PL7.
  4. _Prompt:_ Review the generated artifacts to identify inconsistencies, ambiguities, missing constraints, and derive acceptance test scenarios.
- **Review Findings & Human Interventions:**
  - _Human correction:_ Flagged missing DTO specifications and traceability misalignment in `TASK-ACC-04`.
  - _Human correction:_ Flagged usage of user story keys (`US-ACC-*`) in `TASK-ACC-10`, replaced with atomic requirement IDs.
  - _AI finding accepted:_ Added email normalization (`REQ-ACC-09`) and explicit error JSON response for validation failures.
- **Validation Decision:**  
  The specification set (`requirements.md`, `design.md`, `tasks.md`, `review.md`) is fully consistent with `.ai/steering/` files, respects all project constraints, and is ready for execution in PL7.
