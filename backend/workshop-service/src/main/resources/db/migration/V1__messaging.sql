-- Events waiting to be published, saved with the business change that caused them.
CREATE TABLE outbox_event (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    event_id    CHAR(36)     NOT NULL UNIQUE,
    type        VARCHAR(60)  NOT NULL,
    payload     JSON         NOT NULL,
    occurred_at DATETIME(3)  NOT NULL,
    sent_at     DATETIME(3),
    KEY ix_outbox_event_waiting (sent_at, id)
);

-- Events already handled, so that a repeated one is ignored.
CREATE TABLE processed_event (
    event_id     CHAR(36)    NOT NULL PRIMARY KEY,
    processed_at DATETIME(3) NOT NULL
);
