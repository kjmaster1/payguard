-- One row per transaction processed by the Fraud Engine.
-- transaction_id is UNIQUE to enforce idempotency: if Kafka re-delivers
-- an event after a crash we detect the duplicate and skip re-processing.
CREATE TABLE fraud_decisions (
    id              UUID            PRIMARY KEY,
    transaction_id  UUID            NOT NULL UNIQUE,
    sender_id       UUID            NOT NULL,
    amount          NUMERIC(19, 4)  NOT NULL,
    currency        VARCHAR(3)      NOT NULL,
    decision        VARCHAR(20)     NOT NULL,
    risk_score      INT             NOT NULL,
    reason          VARCHAR(500),
    decided_at      TIMESTAMPTZ     NOT NULL DEFAULT now()
);

CREATE INDEX idx_fraud_decisions_transaction_id ON fraud_decisions(transaction_id);
CREATE INDEX idx_fraud_decisions_sender_id      ON fraud_decisions(sender_id);
CREATE INDEX idx_fraud_decisions_decision       ON fraud_decisions(decision);
CREATE INDEX idx_fraud_decisions_decided_at     ON fraud_decisions(decided_at);
