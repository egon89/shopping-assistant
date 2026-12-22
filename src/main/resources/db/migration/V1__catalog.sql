-- catalog module: products and inventory reservations

CREATE TABLE product (
    id                  VARCHAR(40)    PRIMARY KEY,
    name                VARCHAR(200)   NOT NULL,
    price               NUMERIC(12, 2) NOT NULL,
    available_quantity  INTEGER        NOT NULL,
    version             BIGINT         NOT NULL
);

-- One reservation per order: the order id is the key, which makes reserving idempotent.
CREATE TABLE reservation (
    order_id    VARCHAR(40)              PRIMARY KEY,
    status      VARCHAR(20)              NOT NULL,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE reservation_item (
    order_id    VARCHAR(40) NOT NULL REFERENCES reservation (order_id),
    line        INTEGER     NOT NULL,
    product_id  VARCHAR(40) NOT NULL,
    quantity    INTEGER     NOT NULL,
    PRIMARY KEY (order_id, line)
);
