-- payments module: one payment per order (idempotency through the key)

CREATE TABLE payment (
    order_id    VARCHAR(40)              PRIMARY KEY,
    amount      NUMERIC(12, 2)           NOT NULL,
    status      VARCHAR(20)              NOT NULL,
    reason      VARCHAR(200),
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL
);
