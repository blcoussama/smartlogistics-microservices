package ma.emsi.smartlogistics.simulator;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import ma.emsi.smartlogistics.events.PositionEvent;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/**
 * Toutes les {@code tick-ms} millisecondes, fait avancer chaque véhicule de {@code tick × time-factor} secondes de temps
 * simulé et publie sa position en MQTT (QoS 1) sur {@code slg/vehicles/{id}/gps}, comme le ferait un boîtier embarqué.
 */
@Component
public class GpsPublisher {

    private static final Logger log = LoggerFactory.getLogger(GpsPublisher.class);

    private final TripRegistry trips;
    private final ObjectMapper json;
    private final String url;
    private final double timeFactor;
    private final long tickMs;
    private MqttClient client;

    public GpsPublisher(TripRegistry trips, ObjectMapper json, @Value("${app.mqtt.url:tcp://localhost:1883}") String url,
                        @Value("${app.simulator.time-factor:40}") double timeFactor,
                        @Value("${app.simulator.tick-ms:2000}") long tickMs) {
        this.trips = trips;
        this.json = json;
        this.url = url;
        this.timeFactor = timeFactor;
        this.tickMs = tickMs;
    }

    private synchronized MqttClient client() throws MqttException {
        if (client == null) {
            client = new MqttClient(url, "vehicle-simulator-" + UUID.randomUUID().toString().substring(0, 8), new MemoryPersistence());
        }
        if (!client.isConnected()) {
            MqttConnectOptions options = new MqttConnectOptions();
            options.setAutomaticReconnect(true);
            options.setCleanSession(true);
            client.connect(options);
            log.info("Simulateur connecté au broker MQTT {}", url);
        }
        return client;
    }

    @Scheduled(fixedRateString = "${app.simulator.tick-ms:2000}", initialDelay = 5000)
    public void tick() {
        if (trips.all().isEmpty()) {
            return;
        }
        double simulatedSeconds = tickMs / 1000.0 * timeFactor;
        for (Trip t : trips.all()) {
            if (t.arrived() && t.getLastPublished() != null) {
                continue; // arrivé : dernière position déjà publiée, en attente de la livraison par le chauffeur
            }
            t.advance(simulatedSeconds);
            PositionEvent p = new PositionEvent(t.getVehicleId(), t.getShipmentId(), round(t.lat()), round(t.lng()),
                    t.reportedSpeed(), Instant.now());
            try {
                client().publish("slg/vehicles/" + t.getVehicleId() + "/gps",
                        new MqttMessage(json.writeValueAsBytes(p)) {{ setQos(1); }});
                t.setLastPublished(p.timestamp());
            } catch (Exception e) {
                log.warn("Position non publiée ({}) : {}", t.getTrackingNumber(), e.getMessage());
            }
        }
    }

    private static double round(double v) {
        return Math.round(v * 1_000_000) / 1_000_000.0;
    }

    @PreDestroy
    void close() throws MqttException {
        if (client != null && client.isConnected()) {
            client.disconnect();
        }
    }
}
