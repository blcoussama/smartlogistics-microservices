package ma.emsi.smartlogistics.events;

import java.time.Instant;

/** Position GPS d'un véhicule (capteur MQTT → Kafka {@link Topics#TRACKING_POSITIONS}, clé = shipmentId). */
public record PositionEvent(Long vehicleId, Long shipmentId, double lat, double lng, double speedKmh, Instant timestamp) {
}
