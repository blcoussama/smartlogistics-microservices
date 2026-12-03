-- Modèle de lecture : une ligne par expédition, tenue à jour par les événements (aucun appel à shipment-service).
CREATE TABLE shipment_facts (
    shipment_id         BIGINT PRIMARY KEY,
    tracking_number     VARCHAR(30)    NOT NULL,
    client_id           BIGINT         NOT NULL,
    client_name         VARCHAR(120)   NOT NULL,
    origin_city         VARCHAR(40)    NOT NULL,
    destination_city    VARCHAR(40)    NOT NULL,
    service_level       VARCHAR(20)    NOT NULL,
    weight_kg           DOUBLE PRECISION NOT NULL,
    price_ttc           NUMERIC(12, 2),
    status              VARCHAR(20)    NOT NULL,
    vehicle_id          BIGINT,
    driver_id           BIGINT,
    planned_delivery_at TIMESTAMPTZ,
    delivered_at        TIMESTAMPTZ,
    delayed             BOOLEAN        NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ    NOT NULL,
    updated_at          TIMESTAMPTZ    NOT NULL
);
CREATE INDEX idx_facts_created ON shipment_facts (created_at);
CREATE INDEX idx_facts_delivered ON shipment_facts (delivered_at);

CREATE TABLE daily_reports (
    report_day       DATE PRIMARY KEY,
    created_count    INTEGER        NOT NULL,
    delivered_count  INTEGER        NOT NULL,
    on_time_count    INTEGER        NOT NULL,
    on_time_rate     NUMERIC(5, 2),
    delayed_count    INTEGER        NOT NULL,
    cancelled_count  INTEGER        NOT NULL,
    revenue_ttc      NUMERIC(14, 2) NOT NULL,
    top_routes       VARCHAR(255),
    csv_file         VARCHAR(255)   NOT NULL,
    csv_lines        INTEGER        NOT NULL,
    generated_at     TIMESTAMPTZ    NOT NULL
);
