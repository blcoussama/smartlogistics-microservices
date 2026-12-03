CREATE TABLE tariffs (
    id                    BIGSERIAL PRIMARY KEY,
    version               VARCHAR(20)    NOT NULL UNIQUE,
    base_fee              NUMERIC(10, 2) NOT NULL,
    per_km                NUMERIC(10, 3) NOT NULL,
    per_km_long           NUMERIC(10, 3) NOT NULL,
    per_kg                NUMERIC(10, 3) NOT NULL,
    express_surcharge_pct NUMERIC(5, 2)  NOT NULL,
    tva_rate              NUMERIC(5, 4)  NOT NULL,
    active                BOOLEAN        NOT NULL,
    created_by            VARCHAR(60)    NOT NULL,
    created_at            TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE TABLE invoices (
    id              BIGSERIAL PRIMARY KEY,
    number          VARCHAR(30) UNIQUE,
    shipment_id     BIGINT         NOT NULL UNIQUE,
    tracking_number VARCHAR(30)    NOT NULL,
    client_id       BIGINT         NOT NULL,
    client_name     VARCHAR(120)   NOT NULL,
    client_email    VARCHAR(120),
    route           VARCHAR(80)    NOT NULL,
    weight_kg       DOUBLE PRECISION NOT NULL,
    service_level   VARCHAR(20)    NOT NULL,
    amount_ht       NUMERIC(12, 2) NOT NULL,
    tva             NUMERIC(12, 2) NOT NULL,
    amount_ttc      NUMERIC(12, 2) NOT NULL,
    currency        VARCHAR(3)     NOT NULL DEFAULT 'MAD',
    status          VARCHAR(10)    NOT NULL,
    delivered_at    TIMESTAMPTZ,
    issued_at       TIMESTAMPTZ    NOT NULL DEFAULT now(),
    paid_at         TIMESTAMPTZ
);
CREATE INDEX idx_invoices_client ON invoices (client_id);
CREATE INDEX idx_invoices_status ON invoices (status);
