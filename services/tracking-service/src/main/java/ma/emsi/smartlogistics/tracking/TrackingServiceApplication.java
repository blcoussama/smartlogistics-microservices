package ma.emsi.smartlogistics.tracking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Suivi temps réel : GPS des véhicules reçu en MQTT → Kafka ; Kafka Streams joint chaque position à l'état de
 * l'expédition (ETA, risque de retard) ; historique MongoDB ; diffusion WebSocket (STOMP) vers la carte Angular.
 */
@SpringBootApplication
public class TrackingServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(TrackingServiceApplication.class, args);
    }
}
