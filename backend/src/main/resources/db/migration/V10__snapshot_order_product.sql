ALTER TABLE orders
    ADD COLUMN product_name VARCHAR(255) NULL,
    ADD COLUMN product_price INT NULL;

UPDATE orders o
    JOIN product p ON o.product_id = p.product_id
SET o.product_name = p.product_name,
    o.product_price = o.amount;

ALTER TABLE orders
    MODIFY COLUMN product_name VARCHAR(255) NOT NULL,
    MODIFY COLUMN product_price INT NOT NULL,
    ADD CONSTRAINT ck_orders_product_price CHECK (product_price > 0),
    DROP FOREIGN KEY fk_orders_product;
