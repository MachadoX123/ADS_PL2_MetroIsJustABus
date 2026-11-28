# Proposal: Staff RBAC, Seed Provisioning & Protected Staff Section (RF-017)

## Why
MetroIsJustABus already supports `"passenger"` and `"staff"` roles in the `users` table and JWT claims (`1-feat-account-creation`, `5-feat-login-logout`), and the team decided to provision initial staff accounts via database seed migrations (as seen in `11-feat-disruption-management`). However, `main` currently has:
1. No seeded `staff` account in Core's Flyway migrations to log in out of the box.
2. No `403 FORBIDDEN` JSON access-denied handler, `@EnableMethodSecurity`, or `/api/v1/staff/**` RBAC boundary in Core's `SecurityConfig`.
3. No protected `/staff` section, `RequireStaff` route guard, or staff navigation entry point in the shared React web application.

Implementing `RF-017` establishes the RBAC foundation and protected staff workspace inside the single web app (`AS-02`), unblocking all operational staff features (disruptions, trip capacity, network management, and ticket catalogue).

## What Changes
- **Database Seed (Core):** Add an idempotent Flyway migration (`V15__seed_staff_user.sql`) seeding the operational staff account (`staff@metroisjustabus.pt`) using `WHERE NOT EXISTS` so it remains compatible with `11-feat-disruption-management`'s seed.
- **Backend Core RBAC:** Enable `@EnableMethodSecurity`, add a standard JSON `accessDeniedHandler` (`403 FORBIDDEN`) in `SecurityConfig`, protect `/api/v1/staff/**` with `hasRole("STAFF")`, and expose `GET /api/v1/staff/overview` for verified staff workspace verification.
- **Frontend Protected Staff Section:** Add `RequireStaff` route guard, `StaffDashboard` page at `/staff`, staff navigation link in `Navbar`, route protection on `/dashboard`, and role-aware post-login navigation (`staff` → `/staff`, `passenger` → `/dashboard`).
- **Tests:** Add Core integration tests (`401`, `403`, `200`) and Frontend unit + E2E tests covering staff login, `/staff` access, and passenger denial.

## Out of Scope
- Public or staff-initiated account registration for `staff` users (team decided on database seed provisioning).
- Separate backoffice application (`AS-02` explicitly forbids a separate backoffice app).
- Specific operational staff modules (disruption CRUD `RF-007`–`RF-011`, capacity editor `RF-033`, network CRUD `RF-048`–`RF-049`, ticket catalogue CRUD `RF-019`/`RF-050`), which live in their own feature branches and plug into `/staff`.

## Traceability Matrix
| Requirement / Assumption | Project Statement Section & Quote | Change Element |
|---|---|---|
| `RF-017`, `AS-02` | *Technical Description*: "Operational staff require mechanisms for maintaining network and schedule information" | Core `/api/v1/staff/**` RBAC + Frontend `/staff` section in the same web app |
| `RF-016`, `RF-057` | *Technical Description*: "Passengers may create accounts... Operational staff require mechanisms..." | Staff seed migration + role-aware login flow |
| `RNF-009` | *Deployment and Infrastructure*: "Management of configuration, secrets, persistent data, networks, and service dependencies;" | Server-side `ROLE_STAFF` enforcement, `401`/`403` error envelope, BCrypt cost 12 |
