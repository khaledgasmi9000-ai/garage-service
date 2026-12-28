CREATE TABLE part (
    id                  BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    reference           VARCHAR(60)    NOT NULL UNIQUE,
    name                VARCHAR(120)   NOT NULL,
    unit_price          DECIMAL(12, 3) NOT NULL,
    quantity_on_hand    INT            NOT NULL,
    quantity_reserved   INT            NOT NULL,
    low_stock_threshold INT            NOT NULL,
    active              BOOLEAN        NOT NULL,
    created_at          DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT ck_part_available CHECK (quantity_reserved >= 0 AND quantity_reserved <= quantity_on_hand)
);

CREATE TABLE stock_movement (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    part_id    BIGINT       NOT NULL,
    type       VARCHAR(20)  NOT NULL,
    quantity   INT          NOT NULL,
    reason     VARCHAR(255) NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    created_at DATETIME(3)  NOT NULL,
    FOREIGN KEY (part_id) REFERENCES part (id)
);

CREATE TABLE reservation (
    id              BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    repair_order_id BIGINT        NOT NULL UNIQUE,
    order_number    VARCHAR(30)   NOT NULL,
    status          VARCHAR(20)   NOT NULL,
    -- What was missing at the last attempt. Workshop is told again only when it changes.
    missing         VARCHAR(2000),
    created_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    KEY ix_reservation_status (status, id)
);

CREATE TABLE reservation_line (
    reservation_id BIGINT NOT NULL,
    position       INT    NOT NULL,
    part_id        BIGINT NOT NULL,
    quantity       INT    NOT NULL,
    PRIMARY KEY (reservation_id, position),
    FOREIGN KEY (reservation_id) REFERENCES reservation (id),
    FOREIGN KEY (part_id) REFERENCES part (id)
);
