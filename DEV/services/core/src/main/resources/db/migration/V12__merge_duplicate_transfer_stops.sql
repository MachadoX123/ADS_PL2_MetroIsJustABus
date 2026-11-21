-- Merge duplicate transfer stops so each physical stop is a single entity served by multiple lines.
-- Fixes: Saldanha, São Sebastião, and Campo Grande each existed as two separate rows with different IDs.

-- São Sebastião: keep ...014 (Red Line), merge ...020 (Blue Line) into it
UPDATE line_stops SET stop_id = '550e8400-e29b-41d4-a716-446655440014' WHERE stop_id = '550e8400-e29b-41d4-a716-446655440020';
DELETE FROM stops WHERE id = '550e8400-e29b-41d4-a716-446655440020';

-- Saldanha: keep ...012 (Red Line), merge ...021 (Blue Line) into it
UPDATE line_stops SET stop_id = '550e8400-e29b-41d4-a716-446655440012' WHERE stop_id = '550e8400-e29b-41d4-a716-446655440021';
DELETE FROM stops WHERE id = '550e8400-e29b-41d4-a716-446655440021';

-- Campo Grande: keep ...011 (Red Line), merge ...030 (Green Line) into it
UPDATE line_stops SET stop_id = '550e8400-e29b-41d4-a716-446655440011' WHERE stop_id = '550e8400-e29b-41d4-a716-446655440030';
DELETE FROM stops WHERE id = '550e8400-e29b-41d4-a716-446655440030';
