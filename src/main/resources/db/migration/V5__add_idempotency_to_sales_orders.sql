ALTER TABLE sales_orders
    ADD COLUMN created_by VARCHAR(255),
    ADD COLUMN idempotency_key VARCHAR(255);

CREATE UNIQUE INDEX uk_sales_orders_created_by_idempotency_key
    ON sales_orders (created_by, idempotency_key);
