package ma.emsi.smartlogistics.events;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Événement de cycle de vie d'une expédition, publié par shipment-service sur {@link Topics#SHIPMENT_EVENTS}
 * (clé Kafka = identifiant de l'expédition). Il porte tout ce dont les consommateurs ont besoin, pour qu'aucun
 * d'eux n'ait à interroger la base d'un autre service.
 */
public record ShipmentEvent(
        String eventId,
        String type,
        Long shipmentId,
        String trackingNumber,
        Long clientId,
        String clientName,
        String clientEmail,
        ShipmentStatus status,
        Long vehicleId,
        Long driverId,
        String originCity,
        double originLat,
        double originLng,
        String destinationCity,
        double destinationLat,
        double destinationLng,
        double weightKg,
        String serviceLevel,
        BigDecimal price,
        Instant plannedDeliveryAt,
        Instant deliveredAt,
        boolean delayed,
        Instant occurredAt) {

    public static final String CREATED = "SHIPMENT_CREATED";
    public static final String ASSIGNED = "SHIPMENT_ASSIGNED";
    public static final String STATUS_CHANGED = "SHIPMENT_STATUS_CHANGED";
    public static final String DELAYED = "SHIPMENT_DELAYED";
}
