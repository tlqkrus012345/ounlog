CREATE TABLE product
(
    product_id    BIGINT       NOT NULL AUTO_INCREMENT,
    product_code  VARCHAR(255) NOT NULL,
    product_name  VARCHAR(255) NOT NULL,
    product_price INT          NOT NULL,
    CONSTRAINT pk_product PRIMARY KEY (product_id),
    CONSTRAINT uk_product_code UNIQUE (product_code),
    CONSTRAINT ck_product_price CHECK (product_price > 0)
);

CREATE TABLE orders
(
    order_id   BIGINT       NOT NULL AUTO_INCREMENT,
    member_id  BIGINT       NOT NULL,
    product_id BIGINT       NOT NULL,
    order_code VARCHAR(64)  NOT NULL,
    amount     INT          NOT NULL,
    status     VARCHAR(30)  NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    CONSTRAINT pk_orders PRIMARY KEY (order_id),
    CONSTRAINT uk_orders_order_code UNIQUE (order_code),
    CONSTRAINT fk_orders_member FOREIGN KEY (member_id) REFERENCES member (member_id),
    CONSTRAINT fk_orders_product FOREIGN KEY (product_id) REFERENCES product (product_id),
    CONSTRAINT ck_orders_amount CHECK (amount > 0),
    CONSTRAINT ck_orders_status CHECK (status IN ('PAYMENT_PENDING', 'PAID'))
);
