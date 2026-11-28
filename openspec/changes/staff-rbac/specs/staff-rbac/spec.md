# Delta Spec: Staff RBAC & Protected Staff Section

## ADDED Requirements

### Requirement: Staff account seed provisioning (RF-016, RF-017)
The system SHALL provision an operational staff account via an idempotent Flyway migration in `core_db` so that staff users can authenticate via `POST /api/v1/auth/login`, while public registration (`POST /api/v1/auth/register`) continues to assign only the `"passenger"` role.

#### Scenario: Staff user authenticates with seeded credentials
- **WHEN** a seeded staff user submits valid email and password to `POST /api/v1/auth/login`
- **THEN** the system returns HTTP `200` with a signed JWT containing `role: "staff"` and user summary with `role: "staff"`

#### Scenario: Public registration cannot escalate to staff
- **WHEN** an unauthenticated visitor registers via `POST /api/v1/auth/register`
- **THEN** the created account always has `role: "passenger"`

---

### Requirement: Server-side RBAC enforcement for staff endpoints (RF-017, RNF-009)
The system SHALL enforce `ROLE_STAFF` on `/api/v1/staff/**` endpoints in the Core service and return standardized JSON `401 UNAUTHORIZED` or `403 FORBIDDEN` responses when access is denied.

#### Scenario: Unauthenticated request to staff endpoint is rejected
- **WHEN** an unauthenticated client requests `GET /api/v1/staff/overview`
- **THEN** the Core service returns HTTP `401` with JSON error code `UNAUTHORIZED`

#### Scenario: Authenticated passenger request to staff endpoint is forbidden
- **WHEN** an authenticated user with role `"passenger"` requests `GET /api/v1/staff/overview`
- **THEN** the Core service returns HTTP `403` with JSON error code `FORBIDDEN`

#### Scenario: Authenticated staff request to staff endpoint succeeds
- **WHEN** an authenticated user with role `"staff"` requests `GET /api/v1/staff/overview`
- **THEN** the Core service returns HTTP `200` with the staff workspace overview payload

---

### Requirement: Protected staff section in the shared web app (RF-017, AS-02)
The system SHALL provide a protected `/staff` section within the same React web application, guarded by `RequireStaff`, without creating a separate backoffice application. To avoid disclosing the existence of restricted staff pages, unauthorized visitors (unauthenticated or non-staff users) SHALL see a generic `404 Not Found` page instead of an unauthorized/forbidden message or login redirect.

#### Scenario: Unauthenticated visitor accessing staff route sees Not Found
- **WHEN** an unauthenticated visitor navigates to `/staff`
- **THEN** the web application displays a generic `404 Not Found` page without revealing that a staff page exists or redirecting to `/login`

#### Scenario: Authenticated passenger accessing staff route sees Not Found
- **WHEN** an authenticated passenger navigates to `/staff`
- **THEN** the web application displays a generic `404 Not Found` page without revealing that a staff page exists or displaying an unauthorized/forbidden error

#### Scenario: Authenticated staff accesses staff workspace from navbar or login
- **WHEN** an authenticated staff user logs in or clicks the Staff link in the navbar
- **THEN** the web application displays `/staff` with the staff workspace overview and navigation to operational sections
