# Tasks

## 1. Database Schema

- [x] 1.1 Create Flyway migration V2__create_lines_table.sql for lines table with id uuid name created_at updated_at and verify migration applies successfully
- [x] 1.2 Create Flyway migration V3__create_stops_table.sql for stops table with id uuid name location latitude longitude created_at updated_at and verify migration applies successfully
- [x] 1.3 Create Flyway migration V4__create_line_stops_table.sql for join table with line_id stop_id sequence_number and verify migration applies successfully
- [x] 1.4 Create Flyway migration V5__create_schedules_table.sql for schedules table with id line_id name day_of_week operational_condition is_active and verify migration applies successfully
- [x] 1.5 Create Flyway migration V6__create_planned_trips_table.sql for planned_trips table with id schedule_id trip_number capacity direction and verify migration applies successfully
- [x] 1.6 Create Flyway migration V7__create_trip_stop_times_table.sql for trip_stop_times table with planned_trip_id stop_id expected_time sequence_number and verify migration applies successfully

## 2. Backend - Core Service

- [x] 2.1 Create JPA entity Line.java with id name stopOrder list and verify entity maps correctly to database
- [x] 2.2 Create JPA entity Stop.java with id name location latitude longitude lineIds list and verify entity maps correctly to database
- [x] 2.3 Create JPA entity Schedule.java with id lineId name dayOfWeek operationalCondition isActive and verify entity maps correctly to database
- [x] 2.4 Create JPA entity PlannedTrip.java with id scheduleId tripNumber capacity direction and verify entity maps correctly to database
- [x] 2.5 Create JPA entity TripStopTime.java with id plannedTripId stopId expectedTime sequenceNumber and verify entity maps correctly to database
- [x] 2.6 Create LineRepository.java with findAll findById methods and verify repository tests pass
- [x] 2.7 Create StopRepository.java with findAll findById findByLineId methods and verify repository tests pass
- [x] 2.8 Create ScheduleRepository.java with findByLineId methods and verify repository tests pass
- [x] 2.9 Create PlannedTripRepository.java with findByScheduleId methods and verify repository tests pass
- [x] 2.10 Create LineDto.java StopDto.java ScheduleDto.java PlannedTripDto.java TripStopTimeDto.java records for API responses and verify DTO serialization works
- [x] 2.11 Create LineService.java with business logic for line consultation and verify service tests pass
- [x] 2.12 Create StopService.java with business logic for stop consultation and verify service tests pass
- [x] 2.13 Create ScheduleService.java with business logic for schedule consultation and verify service tests pass
- [x] 2.14 Create LineController.java with GET /api/v1/lines and GET /api/v1/lines/{id} endpoints and verify endpoints return correct data
- [x] 2.15 Create StopController.java with GET /api/v1/stops and GET /api/v1/stops/{id} endpoints and verify endpoints return correct data
- [x] 2.16 Create ScheduleController.java with GET /api/v1/lines/{lineId}/schedules endpoint and verify endpoint returns correct data
- [x] 2.17 Add GlobalExceptionHandler for LINE_NOT_FOUND STOP_NOT_FOUND SCHEDULE_NOT_FOUND errors and verify error handling returns correct HTTP status codes

## 3. API Gateway Configuration

- [x] 3.1 Configure Nginx gateway to route /api/v1/lines/* to Core Service and verify routing works
- [x] 3.2 Configure Nginx gateway to route /api/v1/stops/* to Core Service and verify routing works
- [x] 3.3 Configure Nginx gateway to route /api/v1/lines/{lineId}/schedules/* to Core Service and verify routing works
- [x] 3.4 Add rate limiting for public endpoints per conventions.md and verify rate limiting is active

## 4. Frontend - Web App

- [x] 4.1 Create useLinesApi.ts hook with TanStack Query for line consultation and verify hook returns data
- [x] 4.2 Create useStopsApi.ts hook with TanStack Query for stop consultation and verify hook returns data
- [x] 4.3 Create useSchedulesApi.ts hook with TanStack Query for schedule consultation and verify hook returns data
- [x] 4.4 Create LinesList component to display all lines and verify component renders correctly
- [x] 4.5 Create LineDetail component to display line with ordered stops and verify component renders stops in correct order
- [x] 4.6 Create LineSchedules component to display schedules for a line with planned trips and verify component renders correctly
- [x] 4.7 Create StopsList component to display all stops and verify component renders correctly
- [x] 4.8 Create StopDetail component to display stop with serving lines and verify component renders line list
- [x] 4.9 Add navigation between lines stops and schedules views and verify navigation works

## 5. Testing

- [x] 5.1 Add unit tests for Line Stop Schedule PlannedTrip JPA entities and verify all entity tests pass
- [x] 5.2 Add unit tests for LineService StopService ScheduleService and verify all service tests pass
- [x] 5.3 Add integration tests for LineController with MockMvc and verify all controller tests pass
- [x] 5.4 Add integration tests for StopController with MockMvc and verify all controller tests pass
- [x] 5.5 Add integration tests for ScheduleController with MockMvc and verify all controller tests pass
- [x] 5.6 Add E2E tests with Playwright for line consultation flow and verify tests pass
- [x] 5.7 Add E2E tests with Playwright for stop consultation flow and verify tests pass
- [x] 5.8 Add E2E tests with Playwright for schedule consultation flow and verify tests pass

## 6. Verification

- [x] 6.1 Verify all Gherkin scenarios from spec.md are covered by automated tests and produce evidence report
- [x] 6.2 Verify unauthenticated access to all network consultation endpoints works including schedules
- [x] 6.3 Verify ordered stop sequences are maintained in all line responses
- [x] 6.4 Verify schedule variation by day of week and operational conditions works correctly
- [x] 6.5 Verify schedule hierarchy Schedule PlannedTrip DailyOccurrence is properly implemented
- [x] 6.6 Verify error responses match standard shape from conventions.md
- [x] 6.7 Verify HTTP status codes match conventions.md for all scenarios

## Workflow follow-up

- Archive the change after all tasks are complete and tests pass
- Verify the archived result matches the main specs directory structure
