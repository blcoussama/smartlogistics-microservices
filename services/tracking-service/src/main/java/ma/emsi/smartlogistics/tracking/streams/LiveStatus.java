package ma.emsi.smartlogistics.tracking.streams;

import ma.emsi.smartlogistics.events.ShipmentStatus;

import java.time.Instant;

/** Position enrichie d'une expédition en cours : résultat de la jointure position × expédition (interne : contient l'e-mail du client). */
public record LiveStatus(Long shipmentId, String trackingNumber, Long vehicleId, Long clientId, String clientEmail, Long driverId,
                         ShipmentStatus status, String originCity, String destinationCity, double destinationLat,
                         double destinationLng, double lat, double lng, double speedKmh, double remainingKm,
                         Instant estimatedArrival, Instant plannedDeliveryAt, long delayMinutes, boolean delayRisk,
                         Instant timestamp) {
}
