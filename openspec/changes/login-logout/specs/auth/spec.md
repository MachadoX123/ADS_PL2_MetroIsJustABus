# Delta Specification: Authentication (Login & Logout)

## ADDED Requirements

### Requirement: User Authentication and Login
The system SHALL authenticate passengers and operational staff using their email and password credentials, returning a signed JWT access token containing subject, email, role, and token version claims, along with a user summary upon successful validation, or returning HTTP 401 Unauthorized when credentials are invalid.

#### Scenario: Successful passenger login with valid credentials
- **WHEN** a registered user submits a valid email and correct password to `POST /api/v1/auth/login`
- **THEN** the system returns HTTP 200 OK with a payload containing a valid signed JWT access token (including claims `sub`, `email`, `role`, `ver`, `iat`, `exp`) and user summary (`id`, `name`, `email`, `role`, `createdAt`), excluding sensitive password hashes.

#### Scenario: Failed login due to incorrect password
- **WHEN** a registered user submits a valid email and an incorrect password to `POST /api/v1/auth/login`
- **THEN** the system returns HTTP 401 Unauthorized with standard error code `"INVALID_CREDENTIALS"` and message `"Invalid email or password"`.

#### Scenario: Failed login due to unregistered email
- **WHEN** a user submits an unregistered email and any password to `POST /api/v1/auth/login`
- **THEN** the system returns HTTP 401 Unauthorized with standard error code `"INVALID_CREDENTIALS"` and message `"Invalid email or password"` without revealing whether the email exists.

#### Scenario: Failed login due to invalid request format
- **WHEN** a client submits a login request with missing email, invalid email format, blank password, or password exceeding 128 characters
- **THEN** the system returns HTTP 400 Bad Request with field-level validation errors.

### Requirement: User Session Termination and Server-Side Token Invalidation
The system SHALL allow authenticated users to terminate their active session at any time from the web application by sending a logout request to the server, invalidating all previously issued JWT tokens for that user on the server via token versioning, clearing all client-side authentication tokens and cached query state, and returning the application to an unauthenticated context.

#### Scenario: Server-side token invalidation on logout
- **WHEN** an authenticated user submits a request to `POST /api/v1/auth/logout` with a valid Bearer JWT
- **THEN** the system increments the user's `token_version` in the database, effectively invalidating all previously issued tokens for that user, and returns HTTP 200 OK with confirmation message `"Successfully logged out"`.

#### Scenario: Rejection of revoked or replayed tokens
- **WHEN** a client submits a request to any authenticated endpoint using a JWT token whose `ver` claim is older than the current `token_version` in the database (such as a copied token replayed after logout)
- **THEN** the system rejects the request returning HTTP 401 Unauthorized with standard error code `"INVALID_TOKEN"` and message `"Token has been revoked or expired"`.

#### Scenario: Successful client-side session logout
- **WHEN** an authenticated user clicks the logout action in the web application navigation
- **THEN** the client immediately notifies `POST /api/v1/auth/logout`, removes the stored JWT token from local storage, purges the in-memory query cache (`queryClient.clear()`), updates the application state to unauthenticated, and redirects the user to `/login`.

#### Scenario: Redirection of unauthenticated users from protected routes
- **WHEN** an unauthenticated user or logged-out user attempts to access a protected application route (such as user tickets or staff management)
- **THEN** the application redirects the user to `/login` with an informational notice.

### Requirement: Client-Side Session Storage Security and Role Presentation
The system SHALL restrict client-side persistent storage strictly to the access token, deriving user identity, roles, and authentication status dynamically in-memory from the validated token to prevent client-side role tampering, and SHALL display role indicators exclusively for privileged roles.

#### Scenario: Storage isolation to access token only
- **WHEN** the web application persists authentication state to browser `localStorage`
- **THEN** only the JWT `token` string is written to `auth-storage`, and no plain-text `role`, `user`, or `isAuthenticated` flags are stored in `localStorage`.

#### Scenario: Dynamic user identity and role hydration
- **WHEN** the web application initializes or rehydrates from `localStorage` with a valid non-expired token
- **THEN** the application decodes identity claims (`id`, `name`, `email`, `role`) directly from the JWT payload into memory and sets `isAuthenticated = true`.

#### Scenario: Role badge visibility restricted to privileged staff
- **WHEN** the navigation bar renders for an authenticated user
- **THEN** a role badge is displayed if and only if the user's role is `'staff'`, and ordinary passengers (`'passenger'`) do not see any role badge.
