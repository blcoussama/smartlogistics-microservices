package ma.emsi.smartlogistics.fleet.messaging;

import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.events.Topics;
import ma.emsi.smartlogistics.fleet.service.FleetService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Communication asynchrone : la flotte réagit aux événements d'expédition publiés sur Kafka, sans appel direct.
 * Affectation → véhicule et chauffeur « en mission » ; livraison ou annulation → libérés.
 */
@Component
public class ShipmentEventsListener {

    private final FleetService fleet;

    public ShipmentEventsListener(FleetService fleet) {
        this.fleet = fleet;
    }

    @KafkaListener(topics = Topics.SHIPMENT_EVENTS, groupId = "fleet-service")
    public void onShipmentEvent(ShipmentEvent event) {
        if (ShipmentEvent.ASSIGNED.equals(event.type())) {
            fleet.startMission(event.shipmentId(), event.vehicleId(), event.driverId());
        } else if (event.status() == ShipmentStatus.DELIVERED || event.status() == ShipmentStatus.CANCELLED) {
            fleet.endMission(event.shipmentId());
        }
    }
}
