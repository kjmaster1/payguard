-- Accounts flagged as known fraudsters or sanctioned entities.
-- The Fraud Engine checks this table for every incoming transaction.
-- sender_id is UNIQUE so a single UUID cannot be blacklisted twice.
CREATE TABLE blacklisted_accounts (
    id          UUID            PRIMARY KEY,
    sender_id   UUID            NOT NULL UNIQUE,
    reason      VARCHAR(255)    NOT NULL,
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT now()
);

CREATE INDEX idx_blacklisted_accounts_sender_id ON blacklisted_accounts(sender_id);
