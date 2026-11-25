-- PR #9 review: reproducible ticket catalogue for local/test/dev environments.
-- Illustrative demo amounts, reused from the test fixtures; NOT official fares.
-- This follows Core's versioned seed-migration convention. The migration runs
-- wherever this application version is deployed; it is not profile-restricted.
-- Preserve existing codes, prices, availability, IDs and purchase references.
-- No users, purchases or issued tickets are created; pass activation is unchanged.
INSERT INTO ticket_types
    (code, name, price_amount, currency_code, journey_limit, validity_policy, is_available)
VALUES
    ('SINGLE_JOURNEY', 'Demo - Single Journey', 1.00, 'EUR', 1, 'PER_JOURNEY', TRUE),
    ('TEN_JOURNEYS', 'Demo - 10 Journeys', 2.00, 'EUR', 10, 'PER_JOURNEY', TRUE),
    ('DAILY_24H', 'Demo - Daily Pass (24h)', 3.00, 'EUR', NULL, 'FIRST_ACCEPTED_VALIDATION', TRUE),
    ('MONTHLY_PASS', 'Demo - Monthly Pass', 4.00, 'EUR', NULL, 'FIRST_ACCEPTED_VALIDATION', TRUE)
ON CONFLICT (code) DO NOTHING;
