# Delta Specification: Authentication (Login & Logout)

## ADDED Requirements

### Requirement: User Authentication and Login
The system SHALL authenticate passengers and operational staff using their email and password credentials, returning a signed JWT access token and user summary upon successful validation, or returning HTTP 401 Unauthorized when credentials are invalid.

#### Scenario: Successful passenger login with valid credentials
- **WHEN** a registered user submits a valid email and correct password to `POST /api/v1/auth/login`
- **THEN** the system returns HTTP 200 OK with a payload containing a valid signed JWT access token and user summary (`id`, `name`, `email`, `role`, `createdAt`), excluding sensitive password hashes.

#### Scenario: Failed login due to incorrect password
- **WHEN** a registered user submits a valid email and an incorrect password to `POST /api/v1/auth/login`
- **THEN** the system returns HTTP 401 Unauthorized with standard error code `"INVALID_CREDENTIALS"` and message `"Invalid email or password"`.

#### Scenario: Failed login due to unregistered email
- **WHEN** a user submits an unregistered email and any password to `POST /api/v1/auth/login`
- **THEN** the system returns HTTP 401 Unauthorized with standard error code `"INVALID_CREDENTIALS"` and message `"Invalid email or password"` without revealing whether the email exists.

#### Scenario: Failed login due to invalid request format
- **WHEN** a client submits a login request with missing email, invalid email format, blank password, or password exceeding 128 characters
- **THEN** the system returns HTTP 400 Bad Request with field-level validation errors.

### Requirement: User Session Termination and Logout
The system SHALL allow authenticated users to terminate their active session at any time from the web application, clearing all client-side authentication tokens and session state, and returning the application to an unauthenticated context.

#### Scenario: Successful client-side session logout
- **WHEN** an authenticated user clicks the logout action in the web application navigation
- **THEN** the client immediately removes the stored JWT token and user profile from local storage, purges the in-memory query cache (`queryClient.clear()`), updates the application state to unauthenticated, and redirects the user to the public landing page or login view.

#### Scenario: Redirection of unauthenticated users from protected routes
- **WHEN** an unauthenticated user or logged-out user attempts to access a protected application route (such as user tickets or staff management)
- **THEN** the application redirects the user to `/login` with an informational notice.
