CREATE TABLE notifications (
    id              BIGSERIAL PRIMARY KEY,
    message_id      VARCHAR(60)  NOT NULL UNIQUE,
    category        VARCHAR(40)  NOT NULL,
    channel         VARCHAR(10)  NOT NULL,
    recipient       VARCHAR(120) NOT NULL,
    subject         VARCHAR(200) NOT NULL,
    body            TEXT         NOT NULL,
    shipment_id     BIGINT,
    tracking_number VARCHAR(30),
    status          VARCHAR(10)  NOT NULL,
    error           VARCHAR(255),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_notifications_recipient ON notifications (lower(recipient));
CREATE INDEX idx_notifications_tracking ON notifications (tracking_number);
