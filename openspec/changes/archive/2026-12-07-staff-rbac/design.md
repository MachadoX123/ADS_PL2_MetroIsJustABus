# Technical Design: Staff RBAC & Protected Staff Section (RF-017)

## 1. Architecture & Boundaries
- **Core Service (`DEV/services/core`)**: Remains the sole authority for user identities, roles (`passenger`, `staff`), and authentication.
- **Web App (`DEV/frontend`)**: Houses both passenger views and the protected `/staff` workspace in the same React SPA (`AS-02`). Client-side guards (`RequireStaff`) are UX convenience only; all authorization is enforced server-side (`RNF-009`).

## 2. Database Migration (Flyway)
- Add `DEV/services/core/src/main/resources/db/migration/V15__seed_staff_user.sql`.
- Why `V15`? Branches `11-feat-disruption-management` (`V13`, `V14`) and `12-feat-trip-occupancy-and-capacity` (`V13`) already occupy `V13`–`V14`. Using `V15` prevents Flyway version collisions during merges, and `WHERE NOT EXISTS (SELECT 1 FROM users WHERE LOWER(email) = 'staff@metroisjustabus.pt')` makes it idempotent with `V14__seed_staff_user.sql`.

## 3. Backend Design (Core)
- **`SecurityConfig.java`**:
  - Add `@EnableMethodSecurity`.
  - Add `.accessDeniedHandler(...)` returning HTTP `403` with `{"error":{"code":"FORBIDDEN","message":"Insufficient permissions to access this resource"}}`.
  - Add `.requestMatchers("/api/v1/staff", "/api/v1/staff/**").hasRole("STAFF")` before `.anyRequest().authenticated()`.
- **Package `com.metroisjustabus.core.staff`** (package-by-feature, constructor injection, Java records):
  - `StaffController.java` at `/api/v1/staff`:
    - `GET /api/v1/staff/overview` → returns `StaffOverviewDto(UUID operatorId, String name, String email, String role, List<String> sections)`.

## 4. Sequence Diagram (Staff Workspace Access)
```mermaid
sequenceDiagram
    actor Staff
    participant Web as React Web App
    participant Nginx as Nginx Gateway
    participant Core as Core Service

    Staff->>Web: Login (staff@metroisjustabus.pt)
    Web->>Nginx: POST /api/v1/auth/login
    Nginx->>Core: Forward login
    Core-->>Web: 200 OK { token (role=staff), user }
    Web->>Web: Redirect to /staff (RequireStaff passes)
    Web->>Nginx: GET /api/v1/staff/overview (Bearer token)
    Nginx->>Core: Forward with Authorization
    Core->>Core: JwtAuthenticationFilter -> ROLE_STAFF
    Core-->>Web: 200 OK { operatorId, sections }
```

## 5. Frontend Design (`DEV/frontend`)
- **`src/pages/NotFound.tsx`**:
  - Generic `404 — Page Not Found` view (neutral copy with a link back to `/lines`, without mentioning staff, permissions, or authentication).
- **`src/features/auth/components/RequireStaff.tsx`**:
  - If `!isAuthenticated || !user || user.role !== 'staff'` → renders `<NotFound />` (does not redirect to `/login` or show 401/403, hiding the existence of `/staff` and `/staff/*` pages from unauthorized users).
  - Applied to `/staff`, `/staff/disruptions*`, and `/staff/*` in `App.tsx`.
- **`src/features/auth/components/RequireAuth.tsx`**:
  - Protects `/dashboard` for any authenticated user.
- **`src/pages/Dashboard.tsx`**:
  - Role-aware dashboard rendered at `/dashboard`: renders `<StaffDashboard />` when `user?.role === 'staff'`, and the `Passenger Dashboard` view when `user?.role === 'passenger'`.
- **`src/pages/StaffDashboard.tsx`**:
  - Fetches `GET /api/v1/staff/overview` via `staffApi.ts` / React Query.
  - Displays operator greeting, role badge, and dynamic operational section cards: active modules (e.g. `disruptions` → `<Link to="/staff/disruptions">`) are clickable cards, while pending modules (`network-and-schedules`, `trip-capacity`, `ticket-catalogue`) show `Coming soon`.
- **`src/components/Navbar.tsx`**:
  - Keeps public links (`Timetables & Lines`, `Fake Metro Stops`, `Ticket Catalogue`), `My Tickets` (for authenticated `passenger`), and `Dashboard` (`/dashboard`) for any authenticated user. Does NOT render `Staff Area` or `Disruptions` links in the navbar.
- **`src/pages/Login.tsx`**:
  - Navigates authenticated users to `location.state?.from || '/dashboard'` (regardless of role).
