CREATE TABLE items (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(200)   NOT NULL,
    price       NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    created_at  DATE           NOT NULL DEFAULT CURRENT_DATE,
    updated_at  DATE           NOT NULL DEFAULT CURRENT_DATE
);

CREATE TABLE sales_orders (
    id            BIGSERIAL PRIMARY KEY,
    customer_name VARCHAR(200)   NOT NULL,
    created_at    DATE           NOT NULL,
    cancelled_at  DATE,
    subtotal      NUMERIC(12, 2) NOT NULL CHECK (subtotal >= 0),
    iva           NUMERIC(12, 2) NOT NULL CHECK (iva >= 0),
    total         NUMERIC(12, 2) NOT NULL CHECK (total >= 0)
);

CREATE TABLE sales_order_items (
    id         BIGSERIAL PRIMARY KEY,
    order_id   BIGINT         NOT NULL REFERENCES sales_orders (id) ON DELETE CASCADE,
    item_id    BIGINT         REFERENCES items (id) ON DELETE SET NULL,
    item_name  VARCHAR(200)   NOT NULL,
    unit_price NUMERIC(12, 2) NOT NULL CHECK (unit_price >= 0),
    quantity   INTEGER        NOT NULL CHECK (quantity > 0)
);

CREATE INDEX idx_sales_orders_created_at ON sales_orders (created_at);
CREATE INDEX idx_sales_orders_cancelled_at ON sales_orders (cancelled_at);
CREATE INDEX idx_sales_order_items_order_id ON sales_order_items (order_id);
