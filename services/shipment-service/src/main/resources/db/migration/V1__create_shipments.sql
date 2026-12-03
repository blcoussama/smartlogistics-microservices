CREATE TABLE shipments (
    id                  BIGSERIAL PRIMARY KEY,
    tracking_number     VARCHAR(30) UNIQUE,
    client_id           BIGINT        NOT NULL,
    client_name         VARCHAR(120)  NOT NULL,
    client_email        VARCHAR(120),
    client_verified     BOOLEAN       NOT NULL DEFAULT TRUE,
    origin_city         VARCHAR(30)   NOT NULL,
    destination_city    VARCHAR(30)   NOT NULL,
    distance_km         DOUBLE PRECISION NOT NULL,
    weight_kg           DOUBLE PRECISION NOT NULL,
    description         VARCHAR(255),
    service_level       VARCHAR(20)   NOT NULL,
    status              VARCHAR(20)   NOT NULL,
    vehicle_id          BIGINT,
    driver_id           BIGINT,
    price_ht            NUMERIC(12, 2),
    price_ttc           NUMERIC(12, 2),
    pricing_source      VARCHAR(20),
    planned_delivery_at TIMESTAMPTZ   NOT NULL,
    delivered_at        TIMESTAMPTZ,
    delayed             BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX idx_shipments_status ON shipments (status);
CREATE INDEX idx_shipments_client ON shipments (client_id);
CREATE INDEX idx_shipments_driver ON shipments (driver_id);

CREATE TABLE shipment_history (
    id          BIGSERIAL PRIMARY KEY,
    shipment_id BIGINT       NOT NULL REFERENCES shipments (id) ON DELETE CASCADE,
    status      VARCHAR(20)  NOT NULL,
    changed_by  VARCHAR(60)  NOT NULL,
    comment     VARCHAR(255),
    occurred_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_history_shipment ON shipment_history (shipment_id);
