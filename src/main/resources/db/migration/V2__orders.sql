-- orders module ("orders" instead of "order": ORDER is a reserved word in SQL)

CREATE TABLE orders (
    id                   VARCHAR(40)              PRIMARY KEY,
    customer_id          VARCHAR(80)              NOT NULL,
    status               VARCHAR(30)              NOT NULL,
    cancellation_reason  VARCHAR(200),
    total                NUMERIC(12, 2)           NOT NULL,
    created_at           TIMESTAMP WITH TIME ZONE NOT NULL,
    version              BIGINT                   NOT NULL
);

CREATE TABLE order_item (
    order_id      VARCHAR(40)    NOT NULL REFERENCES orders (id),
    line          INTEGER        NOT NULL,
    product_id    VARCHAR(40)    NOT NULL,
    product_name  VARCHAR(200)   NOT NULL,
    unit_price    NUMERIC(12, 2) NOT NULL,
    quantity      INTEGER        NOT NULL,
    PRIMARY KEY (order_id, line)
);
