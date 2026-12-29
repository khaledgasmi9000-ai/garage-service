-- Copy of the shop settings, for the invoices and the ends of the months. Filled by shop.updated.
CREATE TABLE shop_details (
    id        BIGINT       NOT NULL PRIMARY KEY,
    name      VARCHAR(120) NOT NULL,
    address   VARCHAR(255) NOT NULL,
    phone     VARCHAR(30)  NOT NULL,
    currency  CHAR(3)      NOT NULL,
    time_zone VARCHAR(60)  NOT NULL
);
INSERT INTO shop_details VALUES (1, 'Garage', '', '', 'TND', 'Africa/Tunis');

-- Companies. Workshop owns their details and sends client.updated, Billing owns the mode.
-- Without a tax number, the client is no longer a company.
CREATE TABLE billing_client (
    customer_id  BIGINT       NOT NULL PRIMARY KEY,
    name         VARCHAR(120) NOT NULL,
    contact_name VARCHAR(120) NOT NULL,
    email        VARCHAR(255) NOT NULL,
    phone        VARCHAR(30)  NOT NULL,
    tax_number   VARCHAR(40),
    address      VARCHAR(255),
    mode         VARCHAR(20)  NOT NULL
);

-- Last number given in each yearly series, such as INV-2027.
CREATE TABLE document_number (
    series      VARCHAR(20) NOT NULL PRIMARY KEY,
    last_number BIGINT      NOT NULL
);

-- Everything is copied: later corrections never alter an issued invoice.
CREATE TABLE invoice (
    id             BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    number         VARCHAR(30)    NOT NULL UNIQUE,
    month          CHAR(7),
    customer_id    BIGINT         NOT NULL,
    customer_name  VARCHAR(120)   NOT NULL,
    customer_email VARCHAR(255)   NOT NULL,
    customer_phone VARCHAR(30)    NOT NULL,
    tax_number     VARCHAR(40),
    address        VARCHAR(255),
    subtotal       DECIMAL(14, 3) NOT NULL,
    tax_rate       DECIMAL(5, 2)  NOT NULL,
    tax_amount     DECIMAL(14, 3) NOT NULL,
    total          DECIMAL(14, 3) NOT NULL,
    issued_at      DATETIME(3)    NOT NULL,
    created_at     DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    KEY ix_invoice_issued (issued_at),
    KEY ix_invoice_customer (customer_id)
);

-- Finished repairs. invoice_id is empty while the repair waits for the monthly invoice.
-- The unique repair_order_id makes a second invoice for the same repair impossible.
CREATE TABLE billed_repair (
    id              BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    repair_order_id BIGINT         NOT NULL UNIQUE,
    order_number    VARCHAR(30)    NOT NULL,
    customer_id     BIGINT         NOT NULL,
    mechanic_id     VARCHAR(64),
    plate_number    VARCHAR(30)    NOT NULL,
    vehicle         VARCHAR(130)   NOT NULL,
    subtotal        DECIMAL(12, 3) NOT NULL,
    tax_rate        DECIMAL(5, 2)  NOT NULL,
    tax_amount      DECIMAL(12, 3) NOT NULL,
    total           DECIMAL(12, 3) NOT NULL,
    completed_at    DATETIME(3)    NOT NULL,
    invoice_id      BIGINT,
    created_at      DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    KEY ix_billed_repair_waiting (invoice_id, completed_at),
    FOREIGN KEY (invoice_id) REFERENCES invoice (id)
);

CREATE TABLE billed_repair_line (
    repair_id   BIGINT         NOT NULL,
    position    INT            NOT NULL,
    type        VARCHAR(20)    NOT NULL,
    description VARCHAR(255)   NOT NULL,
    quantity    DECIMAL(12, 3) NOT NULL,
    unit_price  DECIMAL(12, 3) NOT NULL,
    line_total  DECIMAL(12, 3) NOT NULL,
    PRIMARY KEY (repair_id, position),
    FOREIGN KEY (repair_id) REFERENCES billed_repair (id)
);
