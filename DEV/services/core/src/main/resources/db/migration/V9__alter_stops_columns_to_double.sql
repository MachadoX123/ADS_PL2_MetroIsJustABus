-- Alter stops table columns from DECIMAL to DOUBLE PRECISION to match entity type
-- This fixes the Hibernate schema validation error:
-- "wrong column type encountered in column [latitude] in table [stops]; 
--  found [numeric (Types#NUMERIC)], but expecting [float(53) (Types#FLOAT)]"

ALTER TABLE stops ALTER COLUMN latitude TYPE DOUBLE PRECISION USING latitude::DOUBLE PRECISION;
ALTER TABLE stops ALTER COLUMN longitude TYPE DOUBLE PRECISION USING longitude::DOUBLE PRECISION;
