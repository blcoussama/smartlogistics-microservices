package ma.emsi.smartlogistics.shipment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * Cœur métier : expéditions, tarification (gRPC), affectations (Feign + Resilience4J), événements (Kafka),
 * notifications (RabbitMQ) et recherche avancée (GraphQL).
 */
@SpringBootApplication
@EnableFeignClients
public class ShipmentServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(ShipmentServiceApplication.class, args);
    }
}
