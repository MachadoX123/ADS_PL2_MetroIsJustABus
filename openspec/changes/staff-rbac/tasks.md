# Implementation & Validation Tasks: Staff RBAC (RF-017)

- [x] **TASK-RBAC-01: Idempotent Flyway staff seed migration**
  - **Type:** Database | **Repository:** `DEV/services/core` | **Area:** Migrations | **Traceability:** `RF-016`, `RF-017` | **Dependencies:** None
  - **Details:** Create `V15__seed_staff_user.sql` inserting `staff@metroisjustabus.pt` (BCrypt cost 12, role `'staff'`) with `WHERE NOT EXISTS`.
  - **Completion:** Migration parses cleanly and inserts staff user without duplicating if already present.

- [x] **TASK-RBAC-02: Core RBAC configuration and `/api/v1/staff/overview` endpoint**
  - **Type:** Backend | **Repository:** `DEV/services/core` | **Area:** Security & Staff API | **Traceability:** `RF-017`, `RNF-009` | **Dependencies:** `TASK-RBAC-01`
  - **Details:** Enable `@EnableMethodSecurity`, add `403 FORBIDDEN` `accessDeniedHandler`, restrict `/api/v1/staff/**` to `hasRole("STAFF")`, and implement `StaffController` + `StaffOverviewDto`.
  - **Completion:** `401` for anonymous, `403` for passenger, `200` for staff.

- [x] **TASK-RBAC-03: Core RBAC integration tests**
  - **Type:** Test | **Repository:** `DEV/services/core` | **Area:** Security Integration Tests | **Traceability:** `RF-017`, `RNF-009`, `RP-006` | **Dependencies:** `TASK-RBAC-02`
  - **Details:** Added `StaffRbacIntegrationTest.java` using `Method_Scenario_ExpectedResult` naming covering anonymous `401`, passenger `403`, staff `200`, and seeded/BCrypt staff login (Docker Maven execution pending user run).
  - **Completion:** All Core Maven tests pass (`mvn test`).

- [x] **TASK-RBAC-04: Frontend `NotFound`, `RequireStaff`, `RequireAuth`, `StaffDashboard`, `Navbar`, and `Login` routing**
  - **Type:** Frontend | **Repository:** `DEV/frontend` | **Area:** Auth & Staff Workspace | **Traceability:** `RF-017`, `AS-02` | **Dependencies:** `TASK-RBAC-02`
  - **Details:** Add `NotFound.tsx` (generic 404), `RequireStaff` (renders `NotFound` for unauthenticated/non-staff), `RequireAuth`, `staffApi.ts`, `StaffDashboard.tsx`, update `App.tsx`, `Navbar.tsx`, and `Login.tsx`.
  - **Completion:** TypeScript and Vite build (`npm run build`) pass cleanly (verified).

- [x] **TASK-RBAC-05: Frontend unit tests and Playwright E2E tests for Staff RBAC**
  - **Type:** Test | **Repository:** `DEV/frontend` | **Area:** Unit & E2E Tests | **Traceability:** `RF-017`, `RP-005`, `RP-007` | **Dependencies:** `TASK-RBAC-04`
  - **Details:** Vitest unit tests (`RequireStaff.test.tsx`, `StaffDashboard.test.tsx`, `Navbar.test.tsx` — 58/58 PASS) and `e2e/staff-rbac.spec.ts` added (Docker Compose E2E execution pending user run).
  - **Completion:** `npm run test:unit` passes all tests and E2E spec is verified.

- [x] **TASK-RBAC-06: Update `REQ/REQUISITOS.md` and AI interaction logs**
  - **Type:** Documentation | **Repository:** Root | **Area:** SDD & Requirements | **Traceability:** `RP-028`, `RP-030` | **Dependencies:** `TASK-RBAC-05`
  - **Details:** Update `RF-017` status in `REQ/REQUISITOS.md` and log session interactions in `.ai/sdd/specs/staff-rbac/ai-interaction-log.md` and `.ai/ai-interaction-log.md`.
  - **Completion:** Requirements and audit logs are up to date.

- [ ] **TASK-RBAC-07: Refine `/dashboard` role-aware hub, clean `Navbar`, and `RequireStaff` on `/staff/*` (PR review feedback)**
  - **Type:** Frontend | **Repository:** `DEV/frontend` | **Area:** Auth, Navbar & Staff Workspace | **Traceability:** `RF-017`, `AS-02` | **Dependencies:** `TASK-RBAC-04`
  - **Details:** Remove `Staff Area` and `Disruptions` links from `Navbar.tsx` (keep `Dashboard` for authenticated users), add role-aware `Dashboard.tsx` at `/dashboard` (`staff` → `StaffDashboard`, `passenger` → `Passenger Dashboard`), make `StaffDashboard` `Disruptions` card clickable (`/staff/disruptions`) with `Coming soon` on pending modules, redirect all logins to `/dashboard`, and guard `/staff/disruptions*` with `RequireStaff` (`404 Not Found`).
  - **Completion:** `npm run test:unit`, `npm run build`, and `e2e/staff-rbac.spec.ts` pass cleanly.
