# Tasks

## 1. Database Schema

- [ ] 1.1 Create Flyway migration V1__create_lines_table.sql for lines table with id uuid name created_at updated_at and verify migration applies successfully
- [ ] 1.2 Create Flyway migration V2__create_stops_table.sql for stops table with id uuid name location latitude longitude created_at updated_at and verify migration applies successfully
- [ ] 1.3 Create Flyway migration V3__create_line_stops_table.sql for join table with line_id stop_id sequence_number and verify migration applies successfully

## 2. Backend - Core Service

- [ ] 2.1 Create JPA entity Line.java with id name stopOrder list and verify entity maps correctly to database
- [ ] 2.2 Create JPA entity Stop.java with id name location latitude longitude lineIds list and verify entity maps correctly to database
- [ ] 2.3 Create LineRepository.java with findAll findById methods and verify repository tests pass
- [ ] 2.4 Create StopRepository.java with findAll findById findByLineId methods and verify repository tests pass
- [ ] 2.5 Create LineDto.java and StopDto.java records for API responses and verify DTO serialization works
- [ ] 2.6 Create LineService.java with business logic for line consultation and verify service tests pass
- [ ] 2.7 Create StopService.java with business logic for stop consultation and verify service tests pass
- [ ] 2.8 Create LineController.java with GET /api/v1/lines and GET /api/v1/lines/{id} endpoints and verify endpoints return correct data
- [ ] 2.9 Create StopController.java with GET /api/v1/stops and GET /api/v1/stops/{id} endpoints and verify endpoints return correct data
- [ ] 2.10 Add GlobalExceptionHandler for LINE_NOT_FOUND and STOP_NOT_FOUND errors and verify error handling returns correct HTTP status codes

## 3. API Gateway Configuration

- [ ] 3.1 Configure Nginx gateway to route /api/v1/lines/* to Core Service and verify routing works
- [ ] 3.2 Configure Nginx gateway to route /api/v1/stops/* to Core Service and verify routing works
- [ ] 3.3 Add rate limiting for public endpoints per conventions.md and verify rate limiting is active

## 4. Frontend - Web App

- [ ] 4.1 Create useLinesApi.ts hook with TanStack Query for line consultation and verify hook returns data
- [ ] 4.2 Create useStopsApi.ts hook with TanStack Query for stop consultation and verify hook returns data
- [ ] 4.3 Create LinesList component to display all lines and verify component renders correctly
- [ ] 4.4 Create LineDetail component to display line with ordered stops and verify component renders stops in correct order
- [ ] 4.5 Create StopsList component to display all stops and verify component renders correctly
- [ ] 4.6 Create StopDetail component to display stop with serving lines and verify component renders line list
- [ ] 4.7 Add navigation between lines and stops views and verify navigation works

## 5. Testing

- [ ] 5.1 Add unit tests for Line and Stop JPA entities and verify all entity tests pass
- [ ] 5.2 Add unit tests for LineService and StopService and verify all service tests pass
- [ ] 5.3 Add integration tests for LineController with MockMvc and verify all controller tests pass
- [ ] 5.4 Add integration tests for StopController with MockMvc and verify all controller tests pass
- [ ] 5.5 Add E2E tests with Playwright for line consultation flow and verify tests pass
- [ ] 5.6 Add E2E tests with Playwright for stop consultation flow and verify tests pass

## 6. Verification

- [ ] 6.1 Verify all Gherkin scenarios from spec.md are covered by automated tests and produce evidence report
- [ ] 6.2 Verify unauthenticated access to all network consultation endpoints works
- [ ] 6.3 Verify ordered stop sequences are maintained in all line responses
- [ ] 6.4 Verify error responses match standard shape from conventions.md
- [ ] 6.5 Verify HTTP status codes match conventions.md for all scenarios

## Workflow follow-up

- Archive the change after all tasks are complete and tests pass
- Verify the archived result matches the main specs directory structure
