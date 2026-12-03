package ma.emsi.smartlogistics.tracking.live;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Historique des positions (MongoDB : volume élevé, écriture rapide, schéma souple, requêtes par expédition). */
@Document("positions")
@CompoundIndex(name = "shipment_time", def = "{'shipmentId': 1, 'timestamp': 1}")
public record PositionDocument(@Id String id, Long shipmentId, String trackingNumber, Long vehicleId, double lat, double lng,
                               double speedKmh, double remainingKm, Instant estimatedArrival, long delayMinutes,
                               boolean delayRisk, Instant timestamp) {
}
