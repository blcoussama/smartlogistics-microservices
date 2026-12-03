package ma.emsi.smartlogistics.tracking.live;

import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.tracking.streams.LiveStatus;

import java.time.Instant;

/** Vue publique d'une position enrichie (REST et WebSocket) : sans données personnelles. */
public record LiveView(Long shipmentId, String trackingNumber, Long vehicleId, ShipmentStatus status, String originCity,
                       String destinationCity, double destinationLat, double destinationLng, double lat, double lng,
                       double speedKmh, double remainingKm, Instant estimatedArrival, Instant plannedDeliveryAt,
                       long delayMinutes, boolean delayRisk, Instant timestamp) {
    public static LiveView of(LiveStatus s) {
        return new LiveView(s.shipmentId(), s.trackingNumber(), s.vehicleId(), s.status(), s.originCity(), s.destinationCity(),
                s.destinationLat(), s.destinationLng(), s.lat(), s.lng(), s.speedKmh(), s.remainingKm(), s.estimatedArrival(),
                s.plannedDeliveryAt(), s.delayMinutes(), s.delayRisk(), s.timestamp());
    }
}
