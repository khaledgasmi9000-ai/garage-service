-- Private links are never written here.
CREATE TABLE email_log (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    event_id   CHAR(36)     NOT NULL,
    event_type VARCHAR(60)  NOT NULL,
    recipient  VARCHAR(255) NOT NULL,
    subject    VARCHAR(255) NOT NULL,
    status     VARCHAR(20)  NOT NULL,
    error      VARCHAR(500),
    sent_at    DATETIME(3)  NOT NULL,
    KEY ix_email_log_event (event_id)
);
