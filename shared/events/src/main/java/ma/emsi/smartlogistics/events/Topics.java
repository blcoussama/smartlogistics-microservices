package ma.emsi.smartlogistics.events;

/** Noms des topics Kafka et des destinations RabbitMQ partagés par les microservices. */
public final class Topics {
    /** Kafka : cycle de vie des expéditions (création, affectation, changements de statut, retards). */
    public static final String SHIPMENT_EVENTS = "shipment.events";
    /** Kafka : positions GPS des véhicules (pont MQTT → Kafka). */
    public static final String TRACKING_POSITIONS = "tracking.positions";
    /** Kafka : alertes calculées par Kafka Streams (risque de retard). */
    public static final String TRACKING_ALERTS = "tracking.alerts";
    /** Positions enrichies (ETA, retard) calculées par Kafka Streams, pour la carte temps réel et l'historique. */
    public static final String TRACKING_LIVE = "tracking.live";
    /** RabbitMQ : échange des notifications (topic exchange). */
    public static final String NOTIFICATIONS_EXCHANGE = "notifications";
    /** MQTT : topic des capteurs GPS ({vehicleId} = identifiant du véhicule). */
    public static final String MQTT_GPS_TOPIC = "slg/vehicles/+/gps";

    private Topics() {
    }
}
