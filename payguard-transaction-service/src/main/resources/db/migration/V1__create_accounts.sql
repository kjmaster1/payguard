-- V1: Create the accounts table.
-- An account represents a registered payer in the system.
-- The fraud engine uses sender account history for anomaly detection.

CREATE TABLE accounts (
    id          UUID            NOT NULL,
    owner_name  VARCHAR(255)    NOT NULL,
    -- NUMERIC(19,4): up to 15 digits before the decimal, 4 after.
    -- NEVER use FLOAT for money — binary floating point cannot represent
    -- values like 0.10 exactly, causing cumulative rounding errors.
    balance     NUMERIC(19, 4)  NOT NULL DEFAULT 0.0000,
    -- TIMESTAMPTZ stores the moment in UTC regardless of the server's timezone.
    -- Always prefer TIMESTAMPTZ over TIMESTAMP for audit fields.
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_accounts PRIMARY KEY (id),
    CONSTRAINT chk_accounts_balance_non_negative CHECK (balance >= 0)
);

COMMENT ON TABLE accounts IS 'Registered accounts that can send transactions through PayGuard';
