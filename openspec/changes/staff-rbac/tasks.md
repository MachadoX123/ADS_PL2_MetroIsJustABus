# Implementation & Validation Tasks: Staff RBAC (RF-017)

- [ ] **TASK-RBAC-01: Idempotent Flyway staff seed migration**
  - **Type:** Database | **Repository:** `DEV/services/core` | **Area:** Migrations | **Traceability:** `RF-016`, `RF-017` | **Dependencies:** None
  - **Details:** Create `V15__seed_staff_user.sql` inserting `staff@metroisjustabus.pt` (BCrypt cost 12, role `'staff'`) with `WHERE NOT EXISTS`.
  - **Completion:** Migration parses cleanly and inserts staff user without duplicating if already present.

- [ ] **TASK-RBAC-02: Core RBAC configuration and `/api/v1/staff/overview` endpoint**
  - **Type:** Backend | **Repository:** `DEV/services/core` | **Area:** Security & Staff API | **Traceability:** `RF-017`, `RNF-009` | **Dependencies:** `TASK-RBAC-01`
  - **Details:** Enable `@EnableMethodSecurity`, add `403 FORBIDDEN` `accessDeniedHandler`, restrict `/api/v1/staff/**` to `hasRole("STAFF")`, and implement `StaffController` + `StaffOverviewDto`.
  - **Completion:** `401` for anonymous, `403` for passenger, `200` for staff.

- [ ] **TASK-RBAC-03: Core RBAC integration tests**
  - **Type:** Test | **Repository:** `DEV/services/core` | **Area:** Security Integration Tests | **Traceability:** `RF-017`, `RNF-009`, `RP-006` | **Dependencies:** `TASK-RBAC-02`
  - **Details:** Add `StaffRbacIntegrationTest.java` using `Method_Scenario_ExpectedResult` naming covering anonymous `401`, passenger `403`, staff `200`, and seeded/BCrypt staff login.
  - **Completion:** All Core Maven tests pass (`mvn test`).

- [ ] **TASK-RBAC-04: Frontend `NotFound`, `RequireStaff`, `RequireAuth`, `StaffDashboard`, `Navbar`, and `Login` routing**
  - **Type:** Frontend | **Repository:** `DEV/frontend` | **Area:** Auth & Staff Workspace | **Traceability:** `RF-017`, `AS-02` | **Dependencies:** `TASK-RBAC-02`
  - **Details:** Add `NotFound.tsx` (generic 404), `RequireStaff` (renders `NotFound` for unauthenticated/non-staff), `RequireAuth`, `staffApi.ts`, `StaffDashboard.tsx`, update `App.tsx`, `Navbar.tsx`, and `Login.tsx`.
  - **Completion:** TypeScript and Vite build (`npm run build`) pass cleanly.

- [ ] **TASK-RBAC-05: Frontend unit tests and Playwright E2E tests for Staff RBAC**
  - **Type:** Test | **Repository:** `DEV/frontend` | **Area:** Unit & E2E Tests | **Traceability:** `RF-017`, `RP-005`, `RP-007` | **Dependencies:** `TASK-RBAC-04`
  - **Details:** Add Vitest unit tests (`RequireStaff.test.tsx` asserting 404 Not Found for anonymous/passenger, `StaffDashboard.test.tsx`, `Navbar.test.tsx` updates) and `e2e/staff-rbac.spec.ts`.
  - **Completion:** `npm run test:unit` passes all tests and E2E spec is verified.

- [ ] **TASK-RBAC-06: Update `REQ/REQUISITOS.md` and AI interaction logs**
  - **Type:** Documentation | **Repository:** Root | **Area:** SDD & Requirements | **Traceability:** `RP-028`, `RP-030` | **Dependencies:** `TASK-RBAC-05`
  - **Details:** Update `RF-017` status in `REQ/REQUISITOS.md` and log session interactions in `.ai/sdd/specs/staff-rbac/ai-interaction-log.md` and `.ai/ai-interaction-log.md`.
  - **Completion:** Requirements and audit logs are up to date.
