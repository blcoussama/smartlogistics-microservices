package ma.emsi.smartlogistics.report.readmodel;

import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.Topics;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;

/**
 * Projection CQRS : chaque événement d'expédition met à jour sa ligne (upsert PostgreSQL). La date de création est
 * celle du premier événement reçu ; les rejeux sont sans effet (idempotence par clé primaire).
 */
@Component
public class ShipmentFactsProjector {

    private final JdbcClient jdbc;

    public ShipmentFactsProjector(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @KafkaListener(topics = Topics.SHIPMENT_EVENTS, groupId = "report-service")
    public void project(ShipmentEvent e) {
        jdbc.sql("""
                INSERT INTO shipment_facts (shipment_id, tracking_number, client_id, client_name, origin_city, destination_city,
                    service_level, weight_kg, price_ttc, status, vehicle_id, driver_id, planned_delivery_at, delivered_at, delayed,
                    created_at, updated_at)
                VALUES (:id, :tracking, :clientId, :clientName, :origin, :destination, :level, :weight, :price, :status,
                    :vehicle, :driver, :planned, :delivered, :delayed, :at, :at)
                ON CONFLICT (shipment_id) DO UPDATE SET
                    status = EXCLUDED.status, vehicle_id = EXCLUDED.vehicle_id, driver_id = EXCLUDED.driver_id,
                    price_ttc = EXCLUDED.price_ttc, planned_delivery_at = EXCLUDED.planned_delivery_at,
                    delivered_at = EXCLUDED.delivered_at, delayed = shipment_facts.delayed OR EXCLUDED.delayed,
                    updated_at = EXCLUDED.updated_at
                WHERE shipment_facts.updated_at <= EXCLUDED.updated_at
                """)
                .param("id", e.shipmentId())
                .param("tracking", e.trackingNumber())
                .param("clientId", e.clientId())
                .param("clientName", e.clientName())
                .param("origin", e.originCity())
                .param("destination", e.destinationCity())
                .param("level", e.serviceLevel())
                .param("weight", e.weightKg())
                .param("price", e.price())
                .param("status", e.status().name())
                .param("vehicle", e.vehicleId())
                .param("driver", e.driverId())
                .param("planned", ts(e.plannedDeliveryAt()))
                .param("delivered", ts(e.deliveredAt()))
                .param("delayed", e.delayed())
                .param("at", ts(e.occurredAt() != null ? e.occurredAt() : Instant.now()))
                .update();
    }

    private static Timestamp ts(Instant i) {
        return i == null ? null : Timestamp.from(i);
    }
}
