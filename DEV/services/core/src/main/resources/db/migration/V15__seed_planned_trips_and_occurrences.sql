-- Flyway migration: V15__seed_planned_trips_and_occurrences.sql
-- Seeds planned trips and daily occurrences for all schedules (the core of a metro system).
-- Moved from V10 to avoid modifying an already-applied migration (Flyway checksum).
-- Note: uses daily_occurrences (renamed from trip_stop_times in V11).

-- ============================================
-- PLANNED TRIPS: Actual trips for each schedule (the core of a metro system)
-- ============================================
INSERT INTO planned_trips (id, schedule_id, trip_number, capacity, direction) VALUES
-- Red Line Weekday Morning: trips every 15 min from 07:00 to 09:00
('880e8400-e29b-41d4-a716-446655440000', '770e8400-e29b-41d4-a716-446655440000', 'R-M-0700', 50, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440001', '770e8400-e29b-41d4-a716-446655440000', 'R-M-0715', 50, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440002', '770e8400-e29b-41d4-a716-446655440000', 'R-M-0730', 50, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440003', '770e8400-e29b-41d4-a716-446655440000', 'R-M-0745', 50, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440004', '770e8400-e29b-41d4-a716-446655440000', 'R-M-0800', 50, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440005', '770e8400-e29b-41d4-a716-446655440000', 'R-M-0815', 50, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440006', '770e8400-e29b-41d4-a716-446655440000', 'R-M-0830', 50, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440007', '770e8400-e29b-41d4-a716-446655440000', 'R-M-0845', 50, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440008', '770e8400-e29b-41d4-a716-446655440000', 'R-M-0900', 50, 'OUTBOUND'),

-- Red Line Weekday Evening: trips every 20 min from 17:00 to 19:00
('880e8400-e29b-41d4-a716-446655440010', '770e8400-e29b-41d4-a716-446655440001', 'R-E-1700', 60, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440011', '770e8400-e29b-41d4-a716-446655440001', 'R-E-1720', 60, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440012', '770e8400-e29b-41d4-a716-446655440001', 'R-E-1740', 60, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440013', '770e8400-e29b-41d4-a716-446655440001', 'R-E-1800', 60, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440014', '770e8400-e29b-41d4-a716-446655440001', 'R-E-1820', 60, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440015', '770e8400-e29b-41d4-a716-446655440001', 'R-E-1840', 60, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440016', '770e8400-e29b-41d4-a716-446655440001', 'R-E-1900', 60, 'INBOUND'),

-- Red Line Weekend: trips every 30 min from 08:00 to 22:00
('880e8400-e29b-41d4-a716-446655440020', '770e8400-e29b-41d4-a716-446655440002', 'R-W-0800', 40, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440021', '770e8400-e29b-41d4-a716-446655440002', 'R-W-0830', 40, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440022', '770e8400-e29b-41d4-a716-446655440002', 'R-W-0900', 40, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440023', '770e8400-e29b-41d4-a716-446655440002', 'R-W-1000', 40, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440024', '770e8400-e29b-41d4-a716-446655440002', 'R-W-1200', 40, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440025', '770e8400-e29b-41d4-a716-446655440002', 'R-W-1400', 40, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440026', '770e8400-e29b-41d4-a716-446655440002', 'R-W-1600', 40, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440027', '770e8400-e29b-41d4-a716-446655440002', 'R-W-1800', 40, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440028', '770e8400-e29b-41d4-a716-446655440002', 'R-W-2000', 40, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440029', '770e8400-e29b-41d4-a716-446655440002', 'R-W-2200', 40, 'OUTBOUND'),

-- Blue Line Daily Loop: circular trips every 20 min from 06:00 to 23:00
('880e8400-e29b-41d4-a716-446655440030', '770e8400-e29b-41d4-a716-446655440010', 'B-L-0600', 45, 'CIRCULAR'),
('880e8400-e29b-41d4-a716-446655440031', '770e8400-e29b-41d4-a716-446655440010', 'B-L-0620', 45, 'CIRCULAR'),
('880e8400-e29b-41d4-a716-446655440032', '770e8400-e29b-41d4-a716-446655440010', 'B-L-0640', 45, 'CIRCULAR'),
('880e8400-e29b-41d4-a716-446655440033', '770e8400-e29b-41d4-a716-446655440010', 'B-L-0700', 45, 'CIRCULAR'),
('880e8400-e29b-41d4-a716-446655440034', '770e8400-e29b-41d4-a716-446655440010', 'B-L-0900', 45, 'CIRCULAR'),
('880e8400-e29b-41d4-a716-446655440035', '770e8400-e29b-41d4-a716-446655440010', 'B-L-1200', 45, 'CIRCULAR'),
('880e8400-e29b-41d4-a716-446655440036', '770e8400-e29b-41d4-a716-446655440010', 'B-L-1500', 45, 'CIRCULAR'),
('880e8400-e29b-41d4-a716-446655440037', '770e8400-e29b-41d4-a716-446655440010', 'B-L-1800', 45, 'CIRCULAR'),
('880e8400-e29b-41d4-a716-446655440038', '770e8400-e29b-41d4-a716-446655440010', 'B-L-2100', 45, 'CIRCULAR'),
('880e8400-e29b-41d4-a716-446655440039', '770e8400-e29b-41d4-a716-446655440010', 'B-L-2300', 45, 'CIRCULAR'),

-- Green Line University Rush: trips every 10 min from 07:30 to 09:30 and 17:00 to 19:00
('880e8400-e29b-41d4-a716-446655440040', '770e8400-e29b-41d4-a716-446655440020', 'G-U-0730', 35, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440041', '770e8400-e29b-41d4-a716-446655440020', 'G-U-0740', 35, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440042', '770e8400-e29b-41d4-a716-446655440020', 'G-U-0750', 35, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440043', '770e8400-e29b-41d4-a716-446655440020', 'G-U-0800', 35, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440044', '770e8400-e29b-41d4-a716-446655440020', 'G-U-0810', 35, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440045', '770e8400-e29b-41d4-a716-446655440020', 'G-U-0820', 35, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440046', '770e8400-e29b-41d4-a716-446655440020', 'G-U-0830', 35, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440047', '770e8400-e29b-41d4-a716-446655440020', 'G-U-0840', 35, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440048', '770e8400-e29b-41d4-a716-446655440020', 'G-U-0850', 35, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440049', '770e8400-e29b-41d4-a716-446655440020', 'G-U-0900', 35, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440050', '770e8400-e29b-41d4-a716-446655440020', 'G-U-0910', 35, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440051', '770e8400-e29b-41d4-a716-446655440020', 'G-U-0920', 35, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440052', '770e8400-e29b-41d4-a716-446655440020', 'G-U-0930', 35, 'OUTBOUND'),
('880e8400-e29b-41d4-a716-446655440053', '770e8400-e29b-41d4-a716-446655440020', 'G-U-1700', 35, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440054', '770e8400-e29b-41d4-a716-446655440020', 'G-U-1710', 35, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440055', '770e8400-e29b-41d4-a716-446655440020', 'G-U-1720', 35, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440056', '770e8400-e29b-41d4-a716-446655440020', 'G-U-1730', 35, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440057', '770e8400-e29b-41d4-a716-446655440020', 'G-U-1740', 35, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440058', '770e8400-e29b-41d4-a716-446655440020', 'G-U-1750', 35, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440059', '770e8400-e29b-41d4-a716-446655440020', 'G-U-1800', 35, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440060', '770e8400-e29b-41d4-a716-446655440020', 'G-U-1810', 35, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440061', '770e8400-e29b-41d4-a716-446655440020', 'G-U-1820', 35, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440062', '770e8400-e29b-41d4-a716-446655440020', 'G-U-1830', 35, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440063', '770e8400-e29b-41d4-a716-446655440020', 'G-U-1840', 35, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440064', '770e8400-e29b-41d4-a716-446655440020', 'G-U-1850', 35, 'INBOUND'),
('880e8400-e29b-41d4-a716-446655440065', '770e8400-e29b-41d4-a716-446655440020', 'G-U-1900', 35, 'INBOUND');

-- ============================================
-- DAILY OCCURRENCES: expected times at each stop for every planned trip
-- Generated so each trip serves all stops of its line in order, ~2 min between stops
-- ============================================
INSERT INTO daily_occurrences (planned_trip_id, stop_id, expected_time, sequence_number)
SELECT
    pt.id,
    ls.stop_id,
    (t.base_time + (ls.sequence_number - 1) * interval '2 minutes')::time,
    ls.sequence_number
FROM planned_trips pt
JOIN schedules s ON pt.schedule_id = s.id
JOIN line_stops ls ON ls.line_id = s.line_id
CROSS JOIN LATERAL (
    SELECT CASE
        WHEN pt.trip_number LIKE '%-0700' THEN time '07:00:00'
        WHEN pt.trip_number LIKE '%-0715' THEN time '07:15:00'
        WHEN pt.trip_number LIKE '%-0730' THEN time '07:30:00'
        WHEN pt.trip_number LIKE '%-0740' THEN time '07:40:00'
        WHEN pt.trip_number LIKE '%-0745' THEN time '07:45:00'
        WHEN pt.trip_number LIKE '%-0750' THEN time '07:50:00'
        WHEN pt.trip_number LIKE '%-0800' THEN time '08:00:00'
        WHEN pt.trip_number LIKE '%-0810' THEN time '08:10:00'
        WHEN pt.trip_number LIKE '%-0815' THEN time '08:15:00'
        WHEN pt.trip_number LIKE '%-0820' THEN time '08:20:00'
        WHEN pt.trip_number LIKE '%-0830' THEN time '08:30:00'
        WHEN pt.trip_number LIKE '%-0840' THEN time '08:40:00'
        WHEN pt.trip_number LIKE '%-0845' THEN time '08:45:00'
        WHEN pt.trip_number LIKE '%-0850' THEN time '08:50:00'
        WHEN pt.trip_number LIKE '%-0900' THEN time '09:00:00'
        WHEN pt.trip_number LIKE '%-0910' THEN time '09:10:00'
        WHEN pt.trip_number LIKE '%-0920' THEN time '09:20:00'
        WHEN pt.trip_number LIKE '%-0930' THEN time '09:30:00'
        WHEN pt.trip_number LIKE '%-1000' THEN time '10:00:00'
        WHEN pt.trip_number LIKE '%-1200' THEN time '12:00:00'
        WHEN pt.trip_number LIKE '%-1400' THEN time '14:00:00'
        WHEN pt.trip_number LIKE '%-1500' THEN time '15:00:00'
        WHEN pt.trip_number LIKE '%-1600' THEN time '16:00:00'
        WHEN pt.trip_number LIKE '%-1700' THEN time '17:00:00'
        WHEN pt.trip_number LIKE '%-1710' THEN time '17:10:00'
        WHEN pt.trip_number LIKE '%-1720' THEN time '17:20:00'
        WHEN pt.trip_number LIKE '%-1730' THEN time '17:30:00'
        WHEN pt.trip_number LIKE '%-1740' THEN time '17:40:00'
        WHEN pt.trip_number LIKE '%-1750' THEN time '17:50:00'
        WHEN pt.trip_number LIKE '%-1800' THEN time '18:00:00'
        WHEN pt.trip_number LIKE '%-1810' THEN time '18:10:00'
        WHEN pt.trip_number LIKE '%-1820' THEN time '18:20:00'
        WHEN pt.trip_number LIKE '%-1830' THEN time '18:30:00'
        WHEN pt.trip_number LIKE '%-1840' THEN time '18:40:00'
        WHEN pt.trip_number LIKE '%-1850' THEN time '18:50:00'
        WHEN pt.trip_number LIKE '%-1900' THEN time '19:00:00'
        WHEN pt.trip_number LIKE '%-2000' THEN time '20:00:00'
        WHEN pt.trip_number LIKE '%-2100' THEN time '21:00:00'
        WHEN pt.trip_number LIKE '%-2200' THEN time '22:00:00'
        WHEN pt.trip_number LIKE '%-2300' THEN time '23:00:00'
        WHEN pt.trip_number LIKE '%-0600' THEN time '06:00:00'
        WHEN pt.trip_number LIKE '%-0620' THEN time '06:20:00'
        WHEN pt.trip_number LIKE '%-0640' THEN time '06:40:00'
        WHEN pt.trip_number LIKE '%-1720' THEN time '17:20:00'
        WHEN pt.trip_number LIKE '%-1740' THEN time '17:40:00'
        WHEN pt.trip_number LIKE '%-1820' THEN time '18:20:00'
        WHEN pt.trip_number LIKE '%-1840' THEN time '18:40:00'
        ELSE time '08:00:00'
    END AS base_time
) t;

-- ============================================
-- COMMENT: Seed data inserted successfully!
-- Lines: 4 (3 active, 1 inactive)
-- Stops: 20+
-- Line-Stop relationships: 26
-- Schedules: 5
-- Planned Trips: 56
-- Daily Occurrences: auto-generated for all trips x stops
-- ============================================
