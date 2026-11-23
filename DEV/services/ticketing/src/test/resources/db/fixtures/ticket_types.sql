-- TASK-TKP-03: deterministic TEST-ONLY catalogue fixtures.
-- Synthetic amounts used to exercise the schema; NOT approved fares or production seed data.
-- No validity duration is specified here; policy semantics belong to the later validation feature.
-- Isolate fixture-based tests from the runtime demo catalogue added by V3.
-- Loaded only by tests against their disposable Testcontainers database.
TRUNCATE TABLE tickets, purchases, ticket_types CASCADE;

INSERT INTO ticket_types
    (id, code, name, price_amount, currency_code, journey_limit, validity_policy, is_available)
VALUES
    ('00000000-0000-4000-8000-000000000101', 'SINGLE_JOURNEY', 'Fixture: single journey', 1.00, 'EUR', 1, 'PER_JOURNEY', TRUE),
    ('00000000-0000-4000-8000-000000000102', 'TEN_JOURNEYS', 'Fixture: ten journeys', 2.00, 'EUR', 10, 'PER_JOURNEY', TRUE),
    ('00000000-0000-4000-8000-000000000103', 'DAILY_24H', 'Fixture: daily pass', 3.00, 'EUR', NULL, 'FIRST_ACCEPTED_VALIDATION', TRUE),
    ('00000000-0000-4000-8000-000000000104', 'MONTHLY_PASS', 'Fixture: monthly pass', 4.00, 'EUR', NULL, 'FIRST_ACCEPTED_VALIDATION', TRUE);
