package ma.emsi.smartlogistics.shipment.messaging;

import ma.emsi.smartlogistics.events.Topics;
import ma.emsi.smartlogistics.events.TrackingAlert;
import ma.emsi.smartlogistics.shipment.service.ShipmentService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Reçoit les alertes de retard calculées par Kafka Streams (tracking-service) et marque l'expédition « en retard ». */
@Component
public class DelayAlertListener {

    private final ShipmentService shipments;

    public DelayAlertListener(ShipmentService shipments) {
        this.shipments = shipments;
    }

    @KafkaListener(topics = Topics.TRACKING_ALERTS, groupId = "shipment-service")
    public void onAlert(TrackingAlert alert) {
        shipments.onDelayAlert(alert);
    }
}
