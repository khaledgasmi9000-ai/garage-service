-- Events already handled, so that a repeated one is ignored.
CREATE TABLE processed_event (
    event_id     CHAR(36)    NOT NULL PRIMARY KEY,
    processed_at DATETIME(3) NOT NULL
);
