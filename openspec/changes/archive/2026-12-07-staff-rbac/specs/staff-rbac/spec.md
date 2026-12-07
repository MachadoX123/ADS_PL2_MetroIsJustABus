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

The system SHALL provide a role-aware `/dashboard` workspace and protected `/staff/*` routes within the same React web application, guarded by `RequireStaff`, without creating a separate backoffice application or exposing staff-specific links in the top navbar. To avoid disclosing the existence of restricted staff pages, unauthorized visitors (unauthenticated or non-staff users) SHALL see a generic `404 Not Found` page when navigating to any `/staff` or `/staff/*` route.

#### Scenario: Unauthenticated visitor or Authenticated passenger accessing any staff route sees Not Found

- **WHEN** an unauthenticated visitor or authenticated passenger navigates to `/staff` or `/staff/*`
- **THEN** the web application displays a generic `404 Not Found` page without revealing that a staff page exists

#### Scenario: Navbar keeps public links and Dashboard without exposing staff links

- **WHEN** any user (anonymous, passenger, or staff) views the top navbar
- **THEN** the navbar keeps public consultation links (`Timetables & Lines`, `Fake Metro Stops`, `Ticket Catalogue`), shows `My Tickets` only to authenticated passengers, shows `Dashboard` (`/dashboard`) to authenticated users, and does NOT display dedicated staff links (`Staff Area` or `Disruptions`)

#### Scenario: Authenticated staff accesses dynamic workspace from /dashboard

- **WHEN** an authenticated staff user logs in or navigates to `/dashboard`
- **THEN** the web application renders the Staff Operations Workspace with dynamic operational cards from `GET /api/v1/staff/overview`, where active modules (e.g. `Disruptions` → `/staff/disruptions`) are clickable links and unmerged modules display `Coming soon`
