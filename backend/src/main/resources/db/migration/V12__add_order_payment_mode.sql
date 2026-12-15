ALTER TABLE orders
    ADD COLUMN payment_mode VARCHAR(4) NOT NULL DEFAULT 'TEST',
    ADD CONSTRAINT ck_orders_payment_mode CHECK (payment_mode IN ('TEST', 'LIVE'));

ALTER TABLE orders
    ALTER COLUMN payment_mode DROP DEFAULT;
