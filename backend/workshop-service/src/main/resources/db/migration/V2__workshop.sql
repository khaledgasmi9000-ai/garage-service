-- created_at and updated_at are filled in by the database, except where the application needs the value.

CREATE TABLE shop_settings (
    id         BIGINT        NOT NULL PRIMARY KEY,
    shop_name  VARCHAR(120)  NOT NULL,
    address    VARCHAR(255)  NOT NULL,
    phone      VARCHAR(30)   NOT NULL,
    currency   CHAR(3)       NOT NULL,
    tax_rate   DECIMAL(5, 2) NOT NULL,
    labor_rate DECIMAL(12, 3) NOT NULL,
    time_zone  VARCHAR(60)   NOT NULL,
    created_at DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)
);
INSERT INTO shop_settings (id, shop_name, address, phone, currency, tax_rate, labor_rate, time_zone)
VALUES (1, 'My garage', '', '', 'TND', 19, 35, 'Africa/Tunis');

-- Last number given, per kind of document and year. The row lock avoids duplicates.
CREATE TABLE document_number (
    series     VARCHAR(20) NOT NULL PRIMARY KEY,
    last_number BIGINT     NOT NULL
);

CREATE TABLE staff_member (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    keycloak_id VARCHAR(64)  NOT NULL UNIQUE,
    username    VARCHAR(255) NOT NULL UNIQUE,
    full_name   VARCHAR(255) NOT NULL,
    email       VARCHAR(255),
    role        VARCHAR(20)  NOT NULL,
    created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)
);

CREATE TABLE service_offering (
    id          BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(120)   NOT NULL,
    description VARCHAR(500)   NOT NULL,
    price       DECIMAL(12, 3) NOT NULL,
    active      BOOLEAN        NOT NULL,
    created_at  DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at  DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)
);

CREATE TABLE service_offering_part (
    service_offering_id BIGINT       NOT NULL,
    position            INT          NOT NULL,
    part_id             BIGINT       NOT NULL,
    part_name           VARCHAR(120) NOT NULL,
    quantity            INT          NOT NULL,
    PRIMARY KEY (service_offering_id, position),
    FOREIGN KEY (service_offering_id) REFERENCES service_offering (id)
);

CREATE TABLE customer (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    full_name  VARCHAR(120) NOT NULL,
    email      VARCHAR(255) NOT NULL,
    phone      VARCHAR(30)  NOT NULL,
    created_at DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)
);

CREATE TABLE vehicle (
    id           BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    customer_id  BIGINT      NOT NULL,
    plate_number VARCHAR(30) NOT NULL UNIQUE,
    make         VARCHAR(60) NOT NULL,
    model        VARCHAR(60) NOT NULL,
    mileage      INT,
    created_at   DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at   DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    FOREIGN KEY (customer_id) REFERENCES customer (id)
);

CREATE TABLE appointment (
    id             BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    version        BIGINT        NOT NULL,
    type           VARCHAR(20)   NOT NULL,
    source         VARCHAR(20)   NOT NULL,
    status         VARCHAR(20)   NOT NULL,
    contact_name   VARCHAR(120)  NOT NULL,
    contact_email  VARCHAR(255)  NOT NULL,
    contact_phone  VARCHAR(30)   NOT NULL,
    plate_number   VARCHAR(30)   NOT NULL,
    make           VARCHAR(60)   NOT NULL,
    model          VARCHAR(60)   NOT NULL,
    problem        VARCHAR(1000) NOT NULL,
    preferred_at   DATETIME(3)   NOT NULL,
    scheduled_at   DATETIME(3),
    tracking_token VARCHAR(64)   NOT NULL UNIQUE,
    customer_id    BIGINT,
    vehicle_id     BIGINT,
    created_at     DATETIME(3)   NOT NULL,
    updated_at     DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    FOREIGN KEY (customer_id) REFERENCES customer (id),
    FOREIGN KEY (vehicle_id) REFERENCES vehicle (id)
);

CREATE TABLE appointment_service (
    appointment_id      BIGINT         NOT NULL,
    position            INT            NOT NULL,
    service_offering_id BIGINT         NOT NULL,
    service_name        VARCHAR(120)   NOT NULL,
    service_price       DECIMAL(12, 3) NOT NULL,
    PRIMARY KEY (appointment_id, position),
    FOREIGN KEY (appointment_id) REFERENCES appointment (id),
    FOREIGN KEY (service_offering_id) REFERENCES service_offering (id)
);

CREATE TABLE quote (
    id         BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    revision   INT            NOT NULL,
    subtotal   DECIMAL(12, 3) NOT NULL,
    tax_rate   DECIMAL(5, 2)  NOT NULL,
    tax_amount DECIMAL(12, 3) NOT NULL,
    total      DECIMAL(12, 3) NOT NULL,
    sent_at    DATETIME(3),
    decided_at DATETIME(3),
    created_at DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)
);

CREATE TABLE quote_line (
    quote_id    BIGINT         NOT NULL,
    position    INT            NOT NULL,
    type        VARCHAR(20)    NOT NULL,
    part_id     BIGINT,
    description VARCHAR(255)   NOT NULL,
    quantity    DECIMAL(12, 3) NOT NULL,
    unit_price  DECIMAL(12, 3) NOT NULL,
    line_total  DECIMAL(12, 3) NOT NULL,
    PRIMARY KEY (quote_id, position),
    FOREIGN KEY (quote_id) REFERENCES quote (id)
);

CREATE TABLE repair_order (
    id             BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    version        BIGINT        NOT NULL,
    number         VARCHAR(30)   NOT NULL UNIQUE,
    appointment_id BIGINT        NOT NULL UNIQUE,
    mechanic_id    BIGINT,
    quote_id       BIGINT        UNIQUE,
    status         VARCHAR(20)   NOT NULL,
    diagnosis      VARCHAR(2000) NOT NULL,
    closed_at      DATETIME(3),
    created_at     DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at     DATETIME(3)   NOT NULL,
    KEY ix_repair_order_updated (updated_at),
    FOREIGN KEY (appointment_id) REFERENCES appointment (id),
    FOREIGN KEY (mechanic_id) REFERENCES staff_member (id),
    FOREIGN KEY (quote_id) REFERENCES quote (id)
);

-- Texts such as "1 × Timing belt kit", as received from Inventory.
CREATE TABLE repair_order_missing_part (
    repair_order_id BIGINT       NOT NULL,
    position        INT          NOT NULL,
    description     VARCHAR(255) NOT NULL,
    PRIMARY KEY (repair_order_id, position),
    FOREIGN KEY (repair_order_id) REFERENCES repair_order (id)
);

CREATE TABLE order_status_history (
    repair_order_id BIGINT       NOT NULL,
    position        INT          NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    changed_by      VARCHAR(255) NOT NULL,
    changed_at      DATETIME(3)  NOT NULL,
    PRIMARY KEY (repair_order_id, position),
    FOREIGN KEY (repair_order_id) REFERENCES repair_order (id)
);

CREATE TABLE invoice (
    id              BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    number          VARCHAR(30)    NOT NULL UNIQUE,
    repair_order_id BIGINT         NOT NULL UNIQUE,
    customer_name   VARCHAR(120)   NOT NULL,
    customer_email  VARCHAR(255)   NOT NULL,
    customer_phone  VARCHAR(30)    NOT NULL,
    plate_number    VARCHAR(30)    NOT NULL,
    vehicle         VARCHAR(130)   NOT NULL,
    subtotal        DECIMAL(12, 3) NOT NULL,
    tax_rate        DECIMAL(5, 2)  NOT NULL,
    tax_amount      DECIMAL(12, 3) NOT NULL,
    total           DECIMAL(12, 3) NOT NULL,
    issued_at       DATETIME(3)    NOT NULL,
    created_at      DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    KEY ix_invoice_issued (issued_at),
    FOREIGN KEY (repair_order_id) REFERENCES repair_order (id)
);

CREATE TABLE invoice_line (
    invoice_id  BIGINT         NOT NULL,
    position    INT            NOT NULL,
    type        VARCHAR(20)    NOT NULL,
    part_id     BIGINT,
    description VARCHAR(255)   NOT NULL,
    quantity    DECIMAL(12, 3) NOT NULL,
    unit_price  DECIMAL(12, 3) NOT NULL,
    line_total  DECIMAL(12, 3) NOT NULL,
    PRIMARY KEY (invoice_id, position),
    FOREIGN KEY (invoice_id) REFERENCES invoice (id)
);
