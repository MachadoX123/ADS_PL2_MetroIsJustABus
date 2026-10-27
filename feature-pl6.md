# User Account Creation

### User story

"As a passenger, I want to create a personal account, so that I can purchase tickets, track preferred lines/stops, and receive notifications."

### 1. Passages of the project statement that support the feature

- "Passengers should be able to consult the network, lines, stops, schedules, and scheduled trips." (Technical Description, p. 7)
- "Passengers may create accounts and subscribe to information relevant to them. For example,
  a passenger may be interested in a particular line, stop, or scheduled trip." (Technical Description, p. 7)
- "Passengers should be able to control their subscriptions and notification
  preferences." (Technical Description, p. 7)
- "Passengers should be able to acquire tickets and consult the tickets associated with their account." (Technical Description, p. 7)

### 2. Relevant actors, input, outputs and dependencies

- Actor -> Unauthenticated Passenger and Core Service
- Input -> email, password, name
- Output -> User registed in DB (id, email, role:passenger, created_at, password_hash, name); confirmation message if success; authentication token; error message if failed
- Dependencies -> Core Service

### 3. Missing business rules, ambiguities, or potentially conflicting interpretations

- Ambiguities -> any user can register as staff?

- Users can access the network, lines, stops, schedules and scheduled trips without having an account created

### 4. Proposed assumptions and decisions, clearly distinguished from stated project requirements

- Staff accounts are created directly in the DB

- Passwords have minimum amount of characters and are hashed with BCrypt

- Unique e-mails

- Allow users without accounts to access the network, lines, stops, schedules and scheduled trips

### 5. Any external components or interfaces on which the feature depends

- External components -> none

- Interfaces -> register form, REST endpoint for user register
