-- Flyway migration: V15__seed_staff_user.sql
-- Seeds an operational staff account for RBAC verification and staff workspace access (RF-016, RF-017).
-- Uses V15 to avoid Flyway version collisions with V13/V14 in parallel feature branches.
-- Credentials (dev/test): staff@metroisjustabus.pt / staff@metroisjustabus.pt (BCrypt hash, cost 12).

INSERT INTO users (id, email, password_hash, name, role, token_version, created_at, updated_at)
SELECT
    'a0e8400e-29b4-41d4-a716-446655440099',
    'staff@metroisjustabus.pt',
    '$2b$12$PtdVYfwVspiT92J5M7DppeTZqe9qxPE4FcucHVC41tqXCFd4nSmwS',
    'Staff Operator',
    'staff',
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM users WHERE LOWER(email) = 'staff@metroisjustabus.pt'
);
