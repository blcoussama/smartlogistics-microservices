CREATE TABLE vehicles (
    id                  BIGSERIAL PRIMARY KEY,
    plate_number        VARCHAR(20)  NOT NULL UNIQUE,
    type                VARCHAR(20)  NOT NULL,
    model               VARCHAR(60)  NOT NULL,
    capacity_kg         DOUBLE PRECISION NOT NULL,
    status              VARCHAR(20)  NOT NULL DEFAULT 'AVAILABLE',
    current_shipment_id BIGINT,
    home_city           VARCHAR(60)  NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE TABLE drivers (
    id                  BIGSERIAL PRIMARY KEY,
    first_name          VARCHAR(60) NOT NULL,
    last_name           VARCHAR(60) NOT NULL,
    license_number      VARCHAR(30) NOT NULL UNIQUE,
    phone               VARCHAR(30),
    email               VARCHAR(120),
    status              VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    current_shipment_id BIGINT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);
