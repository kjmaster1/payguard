-- V2: Create the transactions table and its indexes.
-- A transaction is a payment from one account to a receiver.
-- receiver_id has no FK because receivers may be external (different bank, etc.)

CREATE TABLE transactions (
    id                  UUID            NOT NULL,
    -- FK to accounts: the sender must be a known account in our system.
    sender_id           UUID            NOT NULL,
    -- No FK on receiver: external accounts are valid targets.
    receiver_id         UUID            NOT NULL,
    amount              NUMERIC(19, 4)  NOT NULL,
    -- ISO 4217 currency code: GBP, USD, EUR — always exactly 3 characters.
    currency            VARCHAR(3)      NOT NULL DEFAULT 'GBP',
    -- Stored as VARCHAR so renaming enum values doesn't corrupt data.
    -- Possible values: PENDING, APPROVED, UNDER_REVIEW, BLOCKED
    status              VARCHAR(20)     NOT NULL DEFAULT 'PENDING',
    -- VARCHAR(45) covers both IPv4 (15 chars) and IPv6 (39 chars).
    sender_ip_address   VARCHAR(45)     NOT NULL,
    -- Nullable: client may not provide geolocation.
    sender_latitude     DOUBLE PRECISION,
    sender_longitude    DOUBLE PRECISION,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_transactions         PRIMARY KEY (id),
    CONSTRAINT fk_transactions_sender  FOREIGN KEY (sender_id) REFERENCES accounts (id),
    CONSTRAINT chk_transactions_amount_positive CHECK (amount > 0)
);

-- Index for "show me all transactions this account sent" — used by the GET endpoint.
CREATE INDEX idx_transactions_sender_id  ON transactions (sender_id);
-- Index for "find all pending transactions" — used operationally.
CREATE INDEX idx_transactions_status     ON transactions (status);
-- Index for time-range queries and ordering.
CREATE INDEX idx_transactions_created_at ON transactions (created_at DESC);

COMMENT ON TABLE transactions IS 'Payment transactions submitted through PayGuard for fraud analysis';
