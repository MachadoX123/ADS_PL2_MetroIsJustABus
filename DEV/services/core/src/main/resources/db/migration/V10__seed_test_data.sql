-- Seed script for testing line and stop functionalities
-- This script inserts realistic test data for the MetroIsJustABus system

-- ============================================
-- STOPS: Bus stops with real coordinates for Lisbon, Portugal
-- ============================================
INSERT INTO stops (id, name, latitude, longitude, description) VALUES
-- Line 1 stops (Red line - Airport to São Sebastião)
('550e8400-e29b-41d4-a716-446655440000', 'Aeroporto', 38.770000, -9.120000, 'Lisbon Humberto Delgado Airport'),
('550e8400-e29b-41d4-a716-446655440001', 'Oriente', 38.768000, -9.098000, 'Gare do Oriente - Main train station'),
('550e8400-e29b-41d4-a716-446655440002', 'Cabreira', 38.766000, -9.095000, 'Cabreira neighborhood'),
('550e8400-e29b-41d4-a716-446655440003', 'Olaias', 38.764000, -9.092000, 'Olaias metro station area'),
('550e8400-e29b-41d4-a716-446655440004', 'Bela Vista', 38.762000, -9.090000, 'Bela Vista park area'),
('550e8400-e29b-41d4-a716-446655440005', 'Chelas', 38.760000, -9.088000, 'Chelas neighborhood'),
('550e8400-e29b-41d4-a716-446655440006', 'Marvila', 38.758000, -9.086000, 'Marvila district'),
('550e8400-e29b-41d4-a716-446655440007', 'Alameda', 38.756000, -9.084000, 'Alameda metro station'),
('550e8400-e29b-41d4-a716-446655440008', 'Areeiro', 38.754000, -9.082000, 'Areeiro neighborhood'),
('550e8400-e29b-41d4-a716-446655440009', 'Roma', 38.752000, -9.080000, 'Roma-Areeiro area'),
('550e8400-e29b-41d4-a716-446655440010', 'Alvalade', 38.750000, -9.078000, 'Alvalade neighborhood'),
('550e8400-e29b-41d4-a716-446655440011', 'Campo Grande', 38.748000, -9.076000, 'Campo Grande area'),
('550e8400-e29b-41d4-a716-446655440012', 'Saldanha', 38.746000, -9.074000, 'Saldanha metro station'),
('550e8400-e29b-41d4-a716-446655440013', 'Picoas', 38.744000, -9.072000, 'Picoas area'),
('550e8400-e29b-41d4-a716-446655440014', 'São Sebastião', 38.742000, -9.070000, 'São Sebastião - End of Red line'),

-- Line 2 stops (Blue line - Circular route)
('550e8400-e29b-41d4-a716-446655440020', 'São Sebastião', 38.742000, -9.070000, 'Transfer to Red line'),
('550e8400-e29b-41d4-a716-446655440021', 'Saldanha', 38.746000, -9.074000, 'Transfer station'),
('550e8400-e29b-41d4-a716-446655440022', 'Rato', 38.740000, -9.080000, 'Rato metro station'),
('550e8400-e29b-41d4-a716-446655440023', 'Baixa-Chiado', 38.715000, -9.140000, 'Downtown Lisbon'),
('550e8400-e29b-41d4-a716-446655440024', 'Cais do Sodré', 38.707000, -9.145000, 'Riverside area'),
('550e8400-e29b-41d4-a716-446655440025', 'Santos', 38.705000, -9.150000, 'Santos neighborhood'),

-- Line 3 stops (Green line - Campus to Cova da Moura)
('550e8400-e29b-41d4-a716-446655440030', 'Campo Grande', 38.748000, -9.076000, 'Transfer to Red line'),
('550e8400-e29b-41d4-a716-446655440031', 'Cidade Universitária', 38.750000, -9.080000, 'University Campus'),
('550e8400-e29b-41d4-a716-446655440032', 'Entre Campos', 38.752000, -9.085000, 'Entre Campos area'),
('550e8400-e29b-41d4-a716-446655440033', 'Campolide', 38.754000, -9.090000, 'Campolide neighborhood'),
('550e8400-e29b-41d4-a716-446655440034', 'Cova da Moura', 38.756000, -9.095000, 'Cova da Moura area');

-- ============================================
-- LINES: Bus line definitions
-- ============================================
INSERT INTO lines (id, name, description, is_active) VALUES
('660e8400-e29b-41d4-a716-446655440000', 'Red Line', 'Airport to São Sebastião - Main line connecting airport to city center', TRUE),
('660e8400-e29b-41d4-a716-446655440001', 'Blue Line', 'Circular Downtown Route - Connects major downtown areas in a loop', TRUE),
('660e8400-e29b-41d4-a716-446655440002', 'Green Line', 'Campus to Cova da Moura - University and residential route', TRUE),
('660e8400-e29b-41d4-a716-446655440003', 'Yellow Line', 'Night Route - Late night service', FALSE);

-- ============================================
-- LINE_STOPS: Which stops belong to which lines
-- ============================================
-- Red Line: Airport to São Sebastião (15 stops)
INSERT INTO line_stops (line_id, stop_id, sequence_number) VALUES
('660e8400-e29b-41d4-a716-446655440000', '550e8400-e29b-41d4-a716-446655440000', 1),
('660e8400-e29b-41d4-a716-446655440000', '550e8400-e29b-41d4-a716-446655440001', 2),
('660e8400-e29b-41d4-a716-446655440000', '550e8400-e29b-41d4-a716-446655440002', 3),
('660e8400-e29b-41d4-a716-446655440000', '550e8400-e29b-41d4-a716-446655440003', 4),
('660e8400-e29b-41d4-a716-446655440000', '550e8400-e29b-41d4-a716-446655440004', 5),
('660e8400-e29b-41d4-a716-446655440000', '550e8400-e29b-41d4-a716-446655440005', 6),
('660e8400-e29b-41d4-a716-446655440000', '550e8400-e29b-41d4-a716-446655440006', 7),
('660e8400-e29b-41d4-a716-446655440000', '550e8400-e29b-41d4-a716-446655440007', 8),
('660e8400-e29b-41d4-a716-446655440000', '550e8400-e29b-41d4-a716-446655440008', 9),
('660e8400-e29b-41d4-a716-446655440000', '550e8400-e29b-41d4-a716-446655440009', 10),
('660e8400-e29b-41d4-a716-446655440000', '550e8400-e29b-41d4-a716-446655440010', 11),
('660e8400-e29b-41d4-a716-446655440000', '550e8400-e29b-41d4-a716-446655440011', 12),
('660e8400-e29b-41d4-a716-446655440000', '550e8400-e29b-41d4-a716-446655440012', 13),
('660e8400-e29b-41d4-a716-446655440000', '550e8400-e29b-41d4-a716-446655440013', 14),
('660e8400-e29b-41d4-a716-446655440000', '550e8400-e29b-41d4-a716-446655440014', 15);

-- Blue Line: Circular route (6 stops)
INSERT INTO line_stops (line_id, stop_id, sequence_number) VALUES
('660e8400-e29b-41d4-a716-446655440001', '550e8400-e29b-41d4-a716-446655440020', 1),
('660e8400-e29b-41d4-a716-446655440001', '550e8400-e29b-41d4-a716-446655440021', 2),
('660e8400-e29b-41d4-a716-446655440001', '550e8400-e29b-41d4-a716-446655440022', 3),
('660e8400-e29b-41d4-a716-446655440001', '550e8400-e29b-41d4-a716-446655440023', 4),
('660e8400-e29b-41d4-a716-446655440001', '550e8400-e29b-41d4-a716-446655440024', 5),
('660e8400-e29b-41d4-a716-446655440001', '550e8400-e29b-41d4-a716-446655440025', 6);

-- Green Line: Campus to Cova da Moura (5 stops)
INSERT INTO line_stops (line_id, stop_id, sequence_number) VALUES
('660e8400-e29b-41d4-a716-446655440002', '550e8400-e29b-41d4-a716-446655440030', 1),
('660e8400-e29b-41d4-a716-446655440002', '550e8400-e29b-41d4-a716-446655440031', 2),
('660e8400-e29b-41d4-a716-446655440002', '550e8400-e29b-41d4-a716-446655440032', 3),
('660e8400-e29b-41d4-a716-446655440002', '550e8400-e29b-41d4-a716-446655440033', 4),
('660e8400-e29b-41d4-a716-446655440002', '550e8400-e29b-41d4-a716-446655440034', 5);

-- ============================================
-- SCHEDULES: Operating schedules for each line
-- ============================================
INSERT INTO schedules (id, line_id, name, day_of_week, operational_condition, is_active) VALUES
-- Red Line schedules
('770e8400-e29b-41d4-a716-446655440000', '660e8400-e29b-41d4-a716-446655440000', 'Weekday Morning', 'MONDAY', 'NORMAL', TRUE),
('770e8400-e29b-41d4-a716-446655440001', '660e8400-e29b-41d4-a716-446655440000', 'Weekday Evening', 'MONDAY', 'NORMAL', TRUE),
('770e8400-e29b-41d4-a716-446655440002', '660e8400-e29b-41d4-a716-446655440000', 'Weekend', 'SATURDAY', 'WEEKEND', TRUE),

-- Blue Line schedules
('770e8400-e29b-41d4-a716-446655440010', '660e8400-e29b-41d4-a716-446655440001', 'Daily Loop', 'MONDAY', 'NORMAL', TRUE),

-- Green Line schedules
('770e8400-e29b-41d4-a716-446655440020', '660e8400-e29b-41d4-a716-446655440002', 'University Rush', 'MONDAY', 'NORMAL', TRUE);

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
INSERT INTO trip_stop_times (planned_trip_id, stop_id, expected_time, sequence_number)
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
