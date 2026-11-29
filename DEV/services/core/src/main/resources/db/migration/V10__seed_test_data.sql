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
-- COMMENT: Seed data inserted successfully!
-- Lines: 4 (3 active, 1 inactive)
-- Stops: 20+
-- Line-Stop relationships: 26
-- Schedules: 5
-- ============================================
