-- One alert row per fraud decision received.
-- transaction_id UNIQUE enforces idempotency: a Kafka re-delivery cannot
-- insert a second alert for the same transaction.
-- acknowledged tracks whether an operator has reviewed the alert.
CREATE TABLE alerts (
    id              UUID            PRIMARY KEY,
    transaction_id  UUID            NOT NULL UNIQUE,
    sender_id       UUID            NOT NULL,
    amount          NUMERIC(19, 4)  NOT NULL,
    currency        VARCHAR(3)      NOT NULL,
    decision        VARCHAR(20)     NOT NULL,
    risk_score      INT             NOT NULL,
    reason          VARCHAR(500),
    acknowledged    BOOLEAN         NOT NULL DEFAULT false,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT now()
);

CREATE INDEX idx_alerts_transaction_id  ON alerts(transaction_id);
CREATE INDEX idx_alerts_sender_id       ON alerts(sender_id);
CREATE INDEX idx_alerts_decision        ON alerts(decision);
CREATE INDEX idx_alerts_acknowledged    ON alerts(acknowledged);
CREATE INDEX idx_alerts_created_at      ON alerts(created_at);
