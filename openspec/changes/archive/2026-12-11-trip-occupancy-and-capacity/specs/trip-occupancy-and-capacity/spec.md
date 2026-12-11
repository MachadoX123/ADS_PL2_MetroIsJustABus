## ADDED Requirements

### Requirement: Staff can set planned trip capacity (RF-033, Must)

The system SHALL store capacity on the planned trip. Staff SHALL be able to set a positive whole number for a trip identified by its line and schedule, including trips on inactive schedules. A stored zero represents capacity awaiting configuration. The staff schedules view SHALL provide a capacity editor.

#### Scenario: CAP-S1 Set an initial capacity

- **WHEN** authenticated staff set a known trip's capacity from zero to 48
- **THEN** the update succeeds and the public schedule reports capacity 48 for that trip

#### Scenario: CAP-S2 Edit an inactive schedule's trip or repeat a value

- **WHEN** staff set a capacity on a trip in an inactive schedule and repeat the same value
- **THEN** the first update persists and the repeat preserves the stored update timestamp

#### Scenario: CAP-S3 Enforce staff access

- **WHEN** an anonymous or invalid session or a passenger requests a capacity change
- **THEN** the API returns 401 or 403 as appropriate and preserves the capacity

#### Scenario: CAP-S4 Reject invalid inputs

- **WHEN** staff send a malformed ID or a body without a positive integer in range
- **THEN** the API returns 400 with the shared error format and preserves the capacity

#### Scenario: CAP-S5 Check the resource hierarchy

- **WHEN** staff supply an unknown trip or a mismatch between the line, schedule and trip
- **THEN** the API returns 404 and preserves existing capacities

#### Scenario: CAP-S6 Persist a change made from the schedules view

- **WHEN** staff submit a valid capacity in the editor and reload the page
- **THEN** the editor confirms the save and the new capacity is visible after reload

#### Scenario: CAP-S7 Keep public timetable access available

- **WHEN** a visitor or passenger opens the same schedules view
- **THEN** the timetable and its capacity are visible and the capacity editor is absent

### Requirement: Count accepted validations by dated occurrence (RF-034, Must)

Core SHALL identify a trip occurrence by the planned trip and the local service date of its scheduled departure. Each occurrence SHALL start at zero and count each distinct accepted validation once. The dated occurrence and its recorded validations SHALL be retained when staff change capacity.

#### Scenario: OCC-S1 Count distinct acceptances

- **WHEN** two distinct accepted validations arrive for the same occurrence
- **THEN** its count increases from zero to one and then to two

#### Scenario: OCC-S2 Preserve the departure date across midnight

- **WHEN** a trip crosses midnight and its occurrence is resolved using the scheduled departure date
- **THEN** the same date resolves to the same occurrence, and a different scheduled date has an independent occurrence and count

#### Scenario: OCC-S3 Handle duplicates and conflicting IDs

- **WHEN** the same validation ID is replayed for the original occurrence or supplied for another occurrence
- **THEN** replay leaves the original count intact, and assigning it to another occurrence is rejected while preserving both counts

#### Scenario: OCC-S4 Reject unknown trips or occurrences

- **WHEN** Core resolves an unknown planned trip or receives a count or record operation for an unknown occurrence
- **THEN** Core returns the corresponding not-found error without creating a record for the unknown ID

#### Scenario: OCC-S5 Handle concurrent resolutions and acceptances

- **WHEN** concurrent requests resolve the same trip and date or record repeated validation IDs
- **THEN** there is one occurrence for the trip and date and one count increment per distinct validation

#### Scenario: OCC-S6 Apply the occupancy schema on installation and upgrade

- **WHEN** Flyway applies the occupancy migration to a new database or upgrades a V15 schema with timetable data
- **THEN** the occurrence and occupancy tables become available and existing capacity and passing times are preserved

#### Scenario: OCC-S7 Keep recorded validations on capacity changes

- **WHEN** staff change capacity or a delete attempts to remove a parent with recorded occupancy
- **THEN** existing validations remain recorded and the occurrence count is preserved

### Requirement: Apply accepted validation events with eventual consistency (RF-035, Must)

Ticketing SHALL stage events for accepted validations in its transactional outbox. Core SHALL apply the shared `ValidationAccepted` event after broker delivery and acknowledge a successful application after the database transaction commits. Duplicate delivery SHALL preserve the count. Failed delivery or processing SHALL follow the outbox retry and the consumer's bounded retry and dead-letter behavior.

#### Scenario: EVT-S1 Update occupancy after event delivery

- **WHEN** Ticketing commits an accepted validation and publishes the event through RabbitMQ
- **THEN** the associated occurrence's count eventually increases by one

#### Scenario: EVT-S2 Recover from rollback or unconfirmed publication

- **WHEN** the validation transaction rolls back or RabbitMQ is unavailable or fails to confirm a routed message
- **THEN** rollback leaves no event and a committed event with an unconfirmed delivery remains pending for retry

#### Scenario: EVT-S3 Acknowledge a redelivery without double counting

- **WHEN** RabbitMQ redelivers an already applied validation event
- **THEN** the consumer acknowledges it and the count stays the same

#### Scenario: EVT-S4 Retry transient failures and dead-letter unresolved failures

- **WHEN** the consumer encounters a transient database failure or receives an invalid event
- **THEN** transient failures get up to three attempts, and unresolved or invalid messages reach the dead-letter queue without an extra count

#### Scenario: EVT-S5 Resume processing after recovery

- **WHEN** a stopped consumer restarts or an operator replays a valid dead-lettered event after correcting the failure
- **THEN** Core applies the event once to its occurrence

### Requirement: Signal full occurrences while continuing to count (RF-036, Must)

An occurrence SHALL be full when its planned trip has positive capacity and the count is equal to or above that capacity. Core SHALL derive this status on read using the latest capacity. A full occurrence SHALL continue to record further distinct accepted validations.

#### Scenario: FULL-S1 Signal full at and above the limit

- **WHEN** the count for a trip of capacity two rises from one to two and then three
- **THEN** the occurrence first becomes full at two and remains full at three

#### Scenario: FULL-S2 Show unconfigured capacity

- **WHEN** an occurrence with stored capacity zero receives an accepted validation
- **THEN** its internal status shows count one and full is false

#### Scenario: FULL-S3 Recalculate after a capacity edit

- **WHEN** staff raise a full occurrence's planned capacity above its count and then lower it below the count
- **THEN** the next reads recalculate full after each edit and show the same count

#### Scenario: FULL-S4 Calculate full independently for each date

- **WHEN** one occurrence of a planned trip reaches capacity
- **THEN** other dated occurrences retain their own full status

#### Scenario: FULL-S5 Report an unknown occurrence

- **WHEN** Core looks up the internal status of an unknown occurrence
- **THEN** it returns `TRIP_OCCURRENCE_NOT_FOUND`

#### Scenario: FULL-S6 Keep counting after the trip fills

- **WHEN** a capacity-one occurrence receives two distinct accepted validations and the first is replayed
- **THEN** the first validation marks the occurrence full, the second raises occupancy to two and replay preserves two

### Requirement: Show availability by service date and role (RF-037, Must and RF-014, Should)

The schedules view SHALL show visitors and passengers capacity, available seats and full status when the data is available for today in Europe/Lisbon or a future date. Staff SHALL also see the exact count and SHALL be able to query past dates. An existing occurrence with zero validations SHALL be distinguishable from a date without a recorded occurrence. Reads SHALL leave occurrence records unchanged.

#### Scenario: VIS-S1 Show public availability

- **WHEN** a visitor queries a current or future occurrence with capacity one and count two
- **THEN** the response shows capacity one, zero available seats and full status, with the exact count visible through the staff view

#### Scenario: VIS-S2 Restrict historical counts to staff

- **WHEN** authenticated staff query a past date and a visitor queries it using the public endpoint
- **THEN** staff receive the exact count and the public request returns 400. Requests without the staff role to the staff endpoint receive 401 or 403 as appropriate.

#### Scenario: VIS-S3 Distinguish missing data from zero

- **WHEN** a date query returns a trip without a recorded occurrence, an occurrence with zero validations and a trip with unconfigured capacity
- **THEN** the response distinguishes missing occurrence data, zero count and missing capacity, and the query creates no occurrence

#### Scenario: VIS-S4 Use local dates and published schedules

- **WHEN** a query is made near midnight in Lisbon or contains an invalid date, an unknown or inactive line, or schedules of differing active states
- **THEN** the public date check uses Lisbon time, invalid identifiers or dates return the applicable error, and the response includes trips for the active schedules of the active line

#### Scenario: VIS-S5 Refresh the view after date, session or data changes

- **WHEN** a user changes date, requests a refresh, signs out from a staff view or encounters a failed occupancy query
- **THEN** the page shows the appropriate date and fields when available, and schedule consultation remains usable with a retry option

#### Scenario: VIS-S6 Observe updated availability after validation

- **WHEN** an accepted validation fills a capacity-one occurrence and the schedules view is refreshed
- **THEN** the public view shows zero seats and full status, and a staff capacity update refreshes the count and availability shown

#### Scenario: VIS-S7 Reach the editor from the staff dashboard

- **WHEN** staff open **Trip Capacity & Occupancy**, select a line and schedule, and save a different capacity
- **THEN** the schedules view displays the exact count and recalculates available seats after the save
