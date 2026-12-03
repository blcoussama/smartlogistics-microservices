package ma.emsi.smartlogistics.events;

import java.time.Instant;

/** Alerte produite par la topologie Kafka Streams du tracking-service sur {@link Topics#TRACKING_ALERTS}. */
public record TrackingAlert(
        String alertId,
        String type,
        Long shipmentId,
        String trackingNumber,
        Long vehicleId,
        String clientEmail,
        double remainingKm,
        Instant estimatedArrival,
        Instant plannedDeliveryAt,
        long delayMinutes,
        Instant occurredAt) {

    public static final String DELAY_RISK = "DELAY_RISK";
}
