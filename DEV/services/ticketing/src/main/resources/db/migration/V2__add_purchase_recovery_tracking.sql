-- TASK-TKP-12: durable bounded reconciliation attempts and short recovery lease.
-- V1 is immutable; no catalogue, price or customer refund rules are added.
ALTER TABLE purchases
    ADD COLUMN recovery_attempts INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN recovery_lease_token UUID,
    ADD COLUMN recovery_lease_until TIMESTAMPTZ,
    ADD CONSTRAINT ck_purchases_recovery_attempts_nonnegative CHECK (recovery_attempts >= 0);
