## ADDED Requirements

### Requirement: Staff can reach and use operational tools (RF-048 to RF-052)

The application SHALL expose the operational workflows from the existing staff dashboard and enforce the staff role on the server for their protected operations, following AS-02 and RF-017.

#### Scenario: STAFF-S01 Staff access and server-side authorization

- **WHEN** a staff user opens the dashboard and follows the operational links, a passenger attempts to call the same protected APIs, and a guest attempts those calls
- **THEN** the staff user can open the workflows, the passenger receives HTTP 403, the guest receives HTTP 401, and existing public consultation remains accessible

### Requirement: Staff maintains the network and stop order (RF-048, Must)

The Core service SHALL allow staff to list, create, edit and deactivate lines and stops and to replace a line's ordered stop sequence atomically. It SHALL preserve the stops and relative order used by active trips until staff adjust or deactivate the conflicting trips.

#### Scenario: NET-S01 Edit and deactivate network resources

- **WHEN** staff creates and edits a line and stops, then deactivates an unused stop and a line
- **THEN** active resources are visible in public queries and deactivated resources remain available in staff queries with their original IDs

#### Scenario: NET-S02 Save a compatible route sequence

- **WHEN** staff submits an ordered list of distinct active stops that preserves the stops and relative order already used by active trips on the line
- **THEN** the entire replacement succeeds and subsequent reads return the submitted order

#### Scenario: NET-S03 Reject a route change that conflicts with active trips

- **WHEN** staff removes or reorders a stop served by an active trip in a way that changes that trip's stop sequence
- **THEN** Core returns HTTP 409 with the conflicting trip IDs, preserves the previous order and accepts a retry once the conflicts have been resolved

#### Scenario: NET-S04 Reject removal of a stop used by an active line

- **WHEN** staff attempts to deactivate a stop still included in an active line
- **THEN** Core returns HTTP 409 and public queries continue to show the stop and its active line membership

### Requirement: Staff maintains schedules, planned trips and capacity (RF-049, Must)

Core SHALL allow staff to list, create, edit and deactivate schedules and their planned trips, including expected stop times and per-trip capacity. It SHALL preserve identifiers referenced by dated occurrences, occupancy and validations.

#### Scenario: PLAN-S01 Create and edit a timetable

- **WHEN** staff creates a schedule with a supported day and operating condition, adds a planned trip with a valid stop sequence and capacity, and changes an expected time
- **THEN** the active schedule appears in the matching public query and the trip displays the revised time and capacity

#### Scenario: PLAN-S02 Reject incompatible paths and retain existing timetable data

- **WHEN** staff submits a trip under an unrelated line or schedule, includes a stop outside the line, or submits a new sequence inconsistent with its direction
- **THEN** Core returns HTTP 404 for an invalid parent association or HTTP 422 for an invalid stop sequence, and preserves the existing timetable

#### Scenario: PLAN-S03 Edit the time of a legacy inbound trip

- **WHEN** staff adjusts a time on an existing inbound trip whose recorded stop sequence follows the line's forward order
- **THEN** the edit succeeds with the original stop sequence and trip ID

#### Scenario: PLAN-S04 Deactivate a timetable or trip and keep historical references

- **WHEN** staff deactivates a planned trip or its schedule after an occurrence has been recorded
- **THEN** public schedules omit the affected trip, staff can still find it, and recorded occurrences and occupancy retain the same references and counts

#### Scenario: PLAN-S05 Change trip capacity with the existing editor

- **WHEN** staff saves a positive capacity for an existing planned trip via the capacity editor
- **THEN** the same capacity is returned by operational and passenger queries where available, and the full indicator follows the existing occupancy rule

### Requirement: Staff manages the fixed ticket catalogue (RF-050, Must)

Ticketing SHALL allow staff to list the four supported ticket types and edit their display name, fixed fare and availability. Existing type codes, eligibility policies, purchase amounts and issued ticket identifiers SHALL remain valid.

#### Scenario: CAT-S01 Change public fare or availability

- **WHEN** staff updates the name, fare and availability of a ticket type
- **THEN** the staff catalogue shows the updated fields and subsequent public catalogue and purchase requests reflect the saved fare and availability

#### Scenario: CAT-S02 Retain the price for a purchase already claimed

- **WHEN** Ticketing has recorded a purchase amount and staff edits the fare before the purchase finishes or is retried
- **THEN** the existing purchase still uses its recorded amount and a new purchase for an available type uses the current fare

#### Scenario: CAT-S03 Reject an invalid catalogue edit

- **WHEN** staff submits a negative fare, excess decimal precision or a blank display name
- **THEN** Ticketing returns HTTP 400 and preserves the previous catalogue entry

#### Scenario: CAT-S04 Confirm the current fare after an interrupted checkout

- **GIVEN** a passenger confirmed a fare and the request was lost before Ticketing recorded the purchase
- **WHEN** staff changes the fare and the passenger checks the purchase using the saved key
- **THEN** the check finds no purchase, the checkout displays the refreshed fare, and a new explicit confirmation is required to create the purchase
- **AND** if the fare changes again before the claim, Ticketing rejects that confirmation before authorizing payment

### Requirement: Staff uses the existing disruption workflow (RF-051, Must)

The application SHALL keep disruption listing, registration, updates and resolution accessible from the staff dashboard using the existing disruption lifecycle and authorization.
Staff SHALL be able to edit the message, the time window and the targets supported by the active disruption's current scope.

#### Scenario: DIS-S01 Manage a disruption from the dashboard

- **WHEN** staff opens Disruptions from the dashboard, records a delay, edits its message and resolves it
- **THEN** the dashboard workflow shows the saved and resolved states, and a non-staff user cannot submit the same writes

#### Scenario: DIS-S02 Change disruption targets or the time window

- **WHEN** staff edits the target or time window of an active disruption
- **THEN** the application saves the supplied fields, preserves the other fields and rejects an empty stop selection or an inverted time window

### Requirement: Staff reports ticket usage and validation activity (RF-052, Must)

Ticketing SHALL provide paginated accepted validation activity and counts of validations and distinct tickets across the full filtered result. Filters SHALL combine a validation time period, line, planned trip and ticket type. Historical trips SHALL remain reportable.

#### Scenario: REP-S01 Combine filters and report usage across pages

- **WHEN** staff combines all four filters with fixtures including validations at both boundaries, two uses of one ticket and unrelated activity
- **THEN** the report includes the start instant and excludes the end instant, returns only matching rows, and calculates validation and distinct ticket totals before pagination

#### Scenario: REP-S02 Include history and handle an empty result

- **WHEN** staff filters for a line with a recorded validation on a deactivated trip, then requests a period with no matching activity
- **THEN** the first report includes the historical activity and the second returns an empty page with zero totals

#### Scenario: REP-S03 Report invalid input and a line lookup failure

- **WHEN** staff sends an invalid period or Core is unavailable during a requested line lookup
- **THEN** Ticketing returns HTTP 400 for the invalid period or HTTP 503 for the dependency failure, and the report screen presents an actionable error

### Requirement: Staff changes reach passengers and generate relevant notifications (RF-053, Must)

Passenger views SHALL reflect committed changes when the affected data is next fetched. Core SHALL durably record events for effective changes to published schedules and for disruption creation, updates and resolution, using the contract shared with Notifications. Notifications SHALL apply subscription matching and preferences through the existing delivery flow.

#### Scenario: PROP-S01 Refresh views after staff changes

- **WHEN** staff saves a route, timetable, capacity, catalogue or disruption change and a passenger returns to or reloads the relevant passenger view
- **THEN** the view reflects the committed operational information

#### Scenario: PROP-S02 Deliver notifications to affected passengers

- **WHEN** staff changes a published trip's expected time or creates, changes or resolves a disruption with subscribers for affected and unrelated targets
- **THEN** eligible subscribers receive the corresponding notification and subscribers outside the affected targets or with that event disabled receive none

#### Scenario: PROP-S03 Recover delivery without duplicate notifications

- **WHEN** publication rolls back or a saved change is published while Notifications is unavailable and its event is later redelivered
- **THEN** the rolled-back change produces no notification, the saved change remains visible to passengers and the eligible passenger receives one notification per enabled channel after recovery

#### Scenario: PROP-S04 Match a disruption to a trip after midnight

- **GIVEN** a Monday trip runs from 23:50 to 00:30 in Europe/Lisbon
- **WHEN** a disruption affecting its line starts at 00:05 on Tuesday
- **THEN** a passenger subscribed to the Monday occurrence receives the notification because its planned times overlap the disruption
- **AND** an occurrence that arrived at 00:03 falls outside the affected interval
