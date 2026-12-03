package ma.emsi.smartlogistics.shipment.messaging;

import ma.emsi.smartlogistics.events.ShipmentEvent;

/** Événement applicatif interne : publié dans la transaction, relayé vers Kafka et RabbitMQ après le commit. */
public record ShipmentChanged(ShipmentEvent event) {
}
